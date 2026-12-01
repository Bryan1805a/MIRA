"""Builds the Chapter 3 report (Vietnamese) as a .docx with live data from the repo."""
import os
import re

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

HERE = os.path.dirname(__file__)
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
IMG = os.path.join(HERE, "img")
OUT = os.path.join(HERE, "Chuong-3-Cai-dat-va-hien-thuc.docx")

BODY_FONT = "Times New Roman"
CODE_FONT = "Consolas"
INK = RGBColor(0x1F, 0x24, 0x30)
MUTED = RGBColor(0x55, 0x5C, 0x6B)


# ---------------------------------------------------------------- helpers
def grab(relative_path, marker, line_count):
    """Returns a real source excerpt starting at the line containing marker."""
    path = os.path.join(ROOT, relative_path)
    with open(path, encoding="utf-8") as handle:
        lines = handle.read().splitlines()

    start = next(
        index for index, line in enumerate(lines) if marker in line
    )
    chunk = lines[start:start + line_count]

    indents = [
        len(line) - len(line.lstrip()) for line in chunk if line.strip()
    ]
    trim = min(indents) if indents else 0

    body_text = "\n".join(
        line[trim:] if len(line) >= trim else line for line in chunk
    )

    if not body_text.rstrip().endswith("}"):
        body_text += "\n// … (phần còn lại được lược bỏ)"

    return body_text


def set_run_font(run, name, size=None, bold=None, italic=None, color=None):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)
    run._element.rPr.rFonts.set(qn("w:cs"), name)
    if size:
        run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold
    if italic is not None:
        run.italic = italic
    if color is not None:
        run.font.color.rgb = color


def shade(paragraph, fill):
    properties = paragraph._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    properties.append(shd)


def body(doc, text, first_line=True, space_after=6, size=12.5):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.space_after = Pt(space_after)
    paragraph.paragraph_format.line_spacing = 1.3
    paragraph.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    if first_line:
        paragraph.paragraph_format.first_line_indent = Cm(1.0)
    run = paragraph.add_run(text)
    set_run_font(run, BODY_FONT, size)
    return paragraph


def bullet(doc, text, size=12.5):
    paragraph = doc.add_paragraph(style="List Bullet")
    paragraph.paragraph_format.space_after = Pt(2)
    paragraph.paragraph_format.line_spacing = 1.25
    run = paragraph.add_run(text)
    set_run_font(run, BODY_FONT, size)


def numbered(doc, text, size=12.5):
    paragraph = doc.add_paragraph(style="List Number")
    paragraph.paragraph_format.space_after = Pt(2)
    paragraph.paragraph_format.line_spacing = 1.25
    run = paragraph.add_run(text)
    set_run_font(run, BODY_FONT, size)


def heading(doc, text, level):
    paragraph = doc.add_heading(level=level)
    paragraph.paragraph_format.space_before = Pt(14 if level == 1 else 10)
    paragraph.paragraph_format.space_after = Pt(8 if level == 1 else 6)
    paragraph.paragraph_format.keep_with_next = True
    if level == 1:
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = paragraph.add_run(text)
    set_run_font(
        run, BODY_FONT, 16 if level == 1 else 13.5, bold=True, color=INK
    )
    return paragraph


def caption(doc, text):
    paragraph = doc.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.paragraph_format.space_before = Pt(2)
    paragraph.paragraph_format.space_after = Pt(10)
    run = paragraph.add_run(text)
    set_run_font(run, BODY_FONT, 10.5, italic=True, color=MUTED)


def code_block(doc, text):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(2)
    paragraph.paragraph_format.space_after = Pt(8)
    paragraph.paragraph_format.left_indent = Cm(0.6)
    paragraph.paragraph_format.line_spacing = 1.0
    paragraph.paragraph_format.keep_together = True
    shade(paragraph, "F3F4F7")
    run = paragraph.add_run(text)
    set_run_font(run, CODE_FONT, 8.4, color=INK)
    return paragraph


def figure(doc, filename, text, width_cm=15.4):
    paragraph = doc.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.paragraph_format.space_before = Pt(6)
    paragraph.paragraph_format.space_after = Pt(2)
    paragraph.paragraph_format.keep_with_next = True
    paragraph.add_run().add_picture(os.path.join(IMG, filename), Cm(width_cm))
    caption(doc, text)


def table(doc, headers, rows, widths_cm, font_size=10.5):
    table_obj = doc.add_table(rows=1, cols=len(headers))
    table_obj.style = "Table Grid"
    table_obj.alignment = WD_TABLE_ALIGNMENT.CENTER

    header_cells = table_obj.rows[0].cells
    for index, title in enumerate(headers):
        cell = header_cells[index]
        cell.width = Cm(widths_cm[index])
        cell.paragraphs[0].text = ""
        run = cell.paragraphs[0].add_run(title)
        set_run_font(run, BODY_FONT, font_size, bold=True)
        cell.paragraphs[0].paragraph_format.space_after = Pt(2)
        shd = OxmlElement("w:shd")
        shd.set(qn("w:val"), "clear")
        shd.set(qn("w:fill"), "EDE9FB")
        cell._tc.get_or_add_tcPr().append(shd)

    for row in rows:
        cells = table_obj.add_row().cells
        for index, value in enumerate(row):
            cells[index].width = Cm(widths_cm[index])
            cells[index].paragraphs[0].text = ""
            run = cells[index].paragraphs[0].add_run(str(value))
            set_run_font(run, BODY_FONT, font_size)
            cells[index].paragraphs[0].paragraph_format.space_after = Pt(2)
            cells[index].paragraphs[0].paragraph_format.line_spacing = 1.1

    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return table_obj


def add_page_number_footer(section, text):
    footer = section.footer
    paragraph = footer.paragraphs[0]
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER

    run = paragraph.add_run(text + "   |   Trang ")
    set_run_font(run, BODY_FONT, 9, color=MUTED)

    field_begin = OxmlElement("w:fldChar")
    field_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = "PAGE"
    field_end = OxmlElement("w:fldChar")
    field_end.set(qn("w:fldCharType"), "end")
    run._r.append(field_begin)
    run._r.append(instr)
    run._r.append(field_end)


def note_box(doc, title, text):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.left_indent = Cm(0.5)
    paragraph.paragraph_format.space_before = Pt(4)
    paragraph.paragraph_format.space_after = Pt(10)
    paragraph.paragraph_format.line_spacing = 1.2
    shade(paragraph, "FFF7E6")
    run = paragraph.add_run(title + " ")
    set_run_font(run, BODY_FONT, 11.5, bold=True)
    run = paragraph.add_run(text)
    set_run_font(run, BODY_FONT, 11.5)


# ---------------------------------------------------------------- document
doc = Document()

section = doc.sections[0]
section.page_width = Cm(21)
section.page_height = Cm(29.7)
section.top_margin = Cm(2.3)
section.bottom_margin = Cm(2.2)
section.left_margin = Cm(3.0)
section.right_margin = Cm(2.0)

normal = doc.styles["Normal"]
normal.font.name = BODY_FONT
normal.font.size = Pt(12.5)
normal._element.rPr.rFonts.set(qn("w:eastAsia"), BODY_FONT)

add_page_number_footer(section, "Chương 3 – Cài đặt và hiện thực")

# Title
title = doc.add_paragraph()
title.alignment = WD_ALIGN_PARAGRAPH.CENTER
title.paragraph_format.space_before = Pt(6)
run = title.add_run("CHƯƠNG 3. CÀI ĐẶT VÀ HIỆN THỰC")
set_run_font(run, BODY_FONT, 17, bold=True, color=INK)

subtitle = doc.add_paragraph()
subtitle.alignment = WD_ALIGN_PARAGRAPH.CENTER
subtitle.paragraph_format.space_after = Pt(14)
run = subtitle.add_run("Ứng dụng MIRA – Memory-Informed Response Agent")
set_run_font(run, BODY_FONT, 12, italic=True, color=MUTED)

body(
    doc,
    "Chương này trình bày quá trình cài đặt và hiện thực ứng dụng MIRA trên hai nền tảng: "
    "ứng dụng di động Android và máy chủ Spring Boot. Nội dung bao gồm môi trường công nghệ, "
    "kiến trúc tổng thể, thiết kế cơ sở dữ liệu, cách hiện thực từng màn hình chức năng, "
    "cơ chế xử lý lỗi – bảo mật, kết quả kiểm thử và phần đối chiếu với yêu cầu của môn học. "
    "Các đoạn mã trích dẫn trong chương được lấy trực tiếp từ mã nguồn của dự án."
)

# 3.1
heading(doc, "3.1. Môi trường và công nghệ sử dụng", 2)

heading(doc, "3.1.1. Phía máy chủ (backend)", 3)
body(
    doc,
    "Máy chủ được viết bằng Java 21 với Spring Boot 4.1.2, đóng gói theo mô hình ba lớp quen thuộc: "
    "Controller tiếp nhận HTTP, Service xử lý nghiệp vụ và Repository truy cập dữ liệu qua Spring Data JPA. "
    "Cơ sở dữ liệu là PostgreSQL 18 (Neon), được quản lý phiên bản bằng Flyway với mười migration "
    "từ V1 đến V10. Bảo mật sử dụng Spring Security, JWT ký HS256 cho access token thời gian ngắn "
    "và refresh token được băm, luân chuyển sau mỗi lần làm mới. Mật khẩu được băm bằng Argon2id."
)
body(
    doc,
    "Máy chủ còn tích hợp Micrometer để xuất số liệu vận hành, Actuator cho health check và "
    "một worker chạy nền phục vụ trích xuất bộ nhớ phong cách. Toàn bộ được đóng gói bằng Dockerfile "
    "và triển khai trên Render tại địa chỉ https://mira-backend-094w.onrender.com."
)

heading(doc, "3.1.2. Phía ứng dụng Android", 3)
body(
    doc,
    "Ứng dụng được viết bằng Java, sử dụng AndroidX và Material 3 (phiên bản 1.14.0), "
    "compileSdk và targetSdk 37, minSdk 26. Giao diện dựng bằng XML kết hợp ViewBinding, "
    "danh sách dùng RecyclerView với ListAdapter và DiffUtil. Việc giao tiếp với máy chủ "
    "thực hiện qua Retrofit 3.0.0 và OkHttp 5.5.1. Access token và refresh token được lưu "
    "trong EncryptedSharedPreferences để không lộ token dưới dạng văn bản thuần."
)
body(
    doc,
    "Nhờ cách tổ chức này, ứng dụng không giữ khóa bí mật máy chủ, không kết nối trực tiếp "
    "cơ sở dữ liệu, và có thể nâng cấp giao diện độc lập với phần máy chủ."
)

heading(doc, "3.1.3. Công cụ và quy trình phát triển", 3)
body(
    doc,
    "Dự án dùng Git và GitHub để quản lý mã nguồn. Mỗi lần đẩy mã lên nhánh main, ba pipeline "
    "GitHub Actions tự động chạy: kiểm thử và đóng gói máy chủ, biên dịch – kiểm thử – lint ứng dụng "
    "Android, và quét bí mật bằng gitleaks. Máy chủ kiểm thử tích hợp dùng Testcontainers để khởi tạo "
    "PostgreSQL thật, nhờ vậy kết quả kiểm thử phản ánh đúng môi trường thật."
)

table(
    doc,
    ["Thành phần", "Công nghệ / phiên bản"],
    [
        ["Ngôn ngữ", "Java 21 (máy chủ), Java (Android)"],
        ["Máy chủ", "Spring Boot 4.1.2, Spring Security, Spring Data JPA"],
        ["Cơ sở dữ liệu", "PostgreSQL 18 (Neon), Flyway V1–V10"],
        ["Ứng dụng", "Material 3 1.14.0, AndroidX, ViewBinding"],
        ["Mạng", "Retrofit 3.0.0, OkHttp 5.5.1, Gson"],
        ["Lưu token", "EncryptedSharedPreferences (Android Keystore)"],
        ["Kiểm thử", "JUnit 5, MockMvc, Testcontainers 18, Gradle 9.9.1"],
        ["Triển khai", "Docker, Render, GitHub Actions"],
    ],
    [4.6, 11.2],
)
caption(doc, "Bảng 3.1. Công nghệ và phiên bản sử dụng trong dự án")

# 3.2
heading(doc, "3.2. Kiến trúc hệ thống và tổ chức mã nguồn", 2)
body(
    doc,
    "MIRA là hệ thống hai tầng: ứng dụng Android đóng vai trò giao diện, toàn bộ dữ liệu và "
    "logic trí tuệ nhân tạo nằm ở máy chủ Spring Boot. Cách tách này cho phép cùng một tài khoản "
    "truy cập lịch sử hội thoại từ nhiều thiết bị, đồng thời giữ khóa API của mô hình ngôn ngữ "
    "ở phía máy chủ thay vì nhúng vào ứng dụng."
)
figure(doc, "fig-architecture.png", "Hình 3.1. Kiến trúc tổng thể của hệ thống MIRA")

heading(doc, "3.2.1. Luồng xử lý một tin nhắn", 3)
body(
    doc,
    "Khi người dùng gửi một tin nhắn, trình tự xử lý diễn ra như sau:",
    first_line=False,
)
numbered(doc, "Ứng dụng hiển thị ngay bong bóng câu hỏi và trạng thái “MIRA đang suy nghĩ” "
              "để người dùng thấy phản hồi tức thì.")
numbered(doc, "Nếu là cuộc hội thoại mới, ứng dụng tạo hội thoại trên máy chủ, rồi mới gửi nội dung.")
numbered(doc, "Yêu cầu gửi kèm một Idempotency-Key sinh ngẫu nhiên, giúp việc gửi lại không tạo "
              "tin nhắn trùng.")
numbered(doc, "Máy chủ lưu tin nhắn người dùng, tạo bản ghi ai_response ở trạng thái PENDING, "
              "ghép ngữ cảnh (tối đa mười tin gần nhất, kèm bộ nhớ phong cách nếu đang bật) và gọi mô hình.")
numbered(doc, "Khi mô hình trả lời, máy chủ lưu tin nhắn trợ lý, chuyển ai_response sang COMPLETED "
              "và trả về cả hai bản ghi trong một phản hồi.")
numbered(doc, "Ứng dụng thay thế bong bóng tạm bằng dữ liệu thật và hiển thị câu trả lời theo hiệu ứng đánh máy.")

heading(doc, "3.2.2. Tổ chức mã nguồn", 3)
body(
    doc,
    "Mã nguồn được chia theo trách nhiệm, mỗi gói đảm nhận một tầng rõ ràng:",
    first_line=False,
)
table(
    doc,
    ["Gói", "Nội dung chính"],
    [
        ["controller", "Các endpoint HTTP: xác thực, hội thoại, tin nhắn, bộ nhớ"],
        ["service", "Nghiệp vụ: gửi tin, retry/regenerate, trích xuất bộ nhớ, giới hạn tần suất"],
        ["repository", "Truy vấn dữ liệu bằng Spring Data JPA"],
        ["entity", "Mười bảy thực thể ánh xạ bảng cơ sở dữ liệu"],
        ["dto", "Đối tượng trao đổi dữ liệu giữa các tầng và với ứng dụng"],
        ["security", "Cấu hình bảo mật, JWT, bộ lọc xác thực"],
        ["ai", "Lớp trừu tượng AIProvider cùng DeepSeekAIProvider và MockAIProvider"],
        ["android/data", "Retrofit API, kho dữ liệu, mô hình và lưu token"],
        ["android/ui", "Adapter, bộ dựng văn bản Markdown, định dạng ngày"],
        ["android/util", "Tiện ích giao diện, insets, chủ đề động"],
    ],
    [4.0, 11.8],
)
caption(doc, "Bảng 3.2. Tổ chức các gói mã nguồn chính")

heading(doc, "3.2.3. Danh sách API chính", 3)
body(
    doc,
    "Máy chủ công bố các endpoint REST dưới tiền tố /api/v1. Bảng 3.3 tóm tắt những endpoint "
    "mà ứng dụng đang sử dụng.",
    first_line=False,
)
table(
    doc,
    ["Phương thức", "Đường dẫn", "Chức năng"],
    [
        ["POST", "/api/v1/auth/register", "Đăng ký tài khoản mới"],
        ["POST", "/api/v1/auth/login", "Đăng nhập, trả access và refresh token"],
        ["POST", "/api/v1/auth/refresh", "Làm mới phiên, luân chuyển refresh token"],
        ["POST", "/api/v1/auth/logout", "Thu hồi phiên hiện tại"],
        ["GET", "/api/v1/me", "Thông tin tài khoản đang đăng nhập"],
        ["GET", "/api/v1/conversations", "Danh sách hội thoại, có phân trang"],
        ["POST", "/api/v1/conversations", "Tạo hội thoại mới"],
        ["DELETE", "/api/v1/conversations/{id}", "Xóa hội thoại và toàn bộ tin nhắn"],
        ["GET", "/api/v1/conversations/{id}/messages", "Danh sách tin nhắn của hội thoại"],
        ["POST", "/api/v1/conversations/{id}/messages", "Gửi tin nhắn (kèm Idempotency-Key)"],
        ["POST", "/api/v1/conversations/{id}/responses/{rid}/retry", "Thử lại phản hồi bị lỗi"],
        ["POST", "/api/v1/conversations/{id}/responses/{rid}/regenerate", "Tạo lại câu trả lời đã hoàn tất"],
        ["GET", "/api/v1/memory/style", "Đọc hồ sơ phong cách giao tiếp"],
        ["PUT", "/api/v1/memory/style", "Ghi đè hồ sơ kèm số phiên bản"],
        ["PATCH", "/api/v1/memory/style/settings", "Bật hoặc tắt áp dụng bộ nhớ"],
        ["DELETE", "/api/v1/memory/style", "Xóa toàn bộ bộ nhớ phong cách"],
        ["GET", "/api/v1/memory/candidates", "Danh sách đề xuất đang chờ duyệt"],
    ],
    [2.6, 8.4, 4.8],
)
caption(doc, "Bảng 3.3. Các endpoint chính của hệ thống")

# 3.3
heading(doc, "3.3. Thiết kế và hiện thực cơ sở dữ liệu", 2)
body(
    doc,
    "Cơ sở dữ liệu gồm mười một bảng, chia thành ba nhóm: tài khoản và phiên đăng nhập, hội thoại "
    "và phản hồi AI, và bộ nhớ phong cách giao tiếp. Hình 3.2 mô tả các bảng cốt lõi cùng quan hệ."
)
figure(doc, "fig-erd.png", "Hình 3.2. Sơ đồ quan hệ các bảng cốt lõi (ERD rút gọn)")

table(
    doc,
    ["Bảng", "Vai trò"],
    [
        ["user_account", "Tài khoản người dùng, email duy nhất, mật khẩu băm Argon2id"],
        ["user_session", "Phiên đăng nhập, refresh token đã băm và trạng thái thu hồi"],
        ["refresh_token_history", "Lịch sử refresh token phục vụ phát hiện phát lại"],
        ["conversation", "Hội thoại của từng người dùng, tiêu đề và thời điểm cập nhật"],
        ["message", "Tin nhắn theo vai trò USER/ASSISTANT, nội dung văn bản"],
        ["ai_response", "Phản hồi logic cho một tin nhắn người dùng, trạng thái và khóa idempotency"],
        ["ai_processing_attempt", "Từng lần gọi mô hình: số thứ tự, kết cục, mã lỗi"],
        ["user_style_profile", "Hồ sơ phong cách giao tiếp, phiên bản OCC, JSONB"],
        ["user_memory_control", "Công tắc bật/tắt bộ nhớ và bộ đếm thế hệ"],
        ["memory_extraction_job", "Công việc trích xuất bộ nhớ chạy nền, có retry"],
        ["user_memory_candidate", "Đề xuất sở thích suy luận chờ người dùng xác nhận"],
    ],
    [4.4, 11.4],
)
caption(doc, "Bảng 3.4. Danh sách các bảng trong cơ sở dữ liệu")

heading(doc, "3.3.1. Ràng buộc toàn vẹn dữ liệu", 3)
body(
    doc,
    "Thay vì kiểm tra bằng mã ở mọi nơi, dự án đặt các ràng buộc ngay trong cơ sở dữ liệu để dữ liệu "
    "sai không thể tồn tại:",
    first_line=False,
)
bullet(doc, "Mỗi tin nhắn người dùng chỉ có một phản hồi logic: ràng buộc UNIQUE trên "
            "ai_response.user_message_id.")
bullet(doc, "Trạng thái COMPLETED bắt buộc phải có tin nhắn trả lời, còn PENDING thì không, "
            "thể hiện bằng ràng buộc CHECK.")
bullet(doc, "Mỗi lần thử có số thứ tự tăng dần và duy nhất trong một phản hồi.")
bullet(doc, "Khóa idempotency của lần thử là duy nhất trên từng phản hồi, nhờ vậy gửi lặp "
            "không sinh thêm lần gọi mô hình.")
bullet(doc, "Xóa hội thoại sẽ xóa dây chuyền tin nhắn và phản hồi nhờ khóa ngoại ON DELETE CASCADE.")

heading(doc, "3.3.2. Vì sao dùng PostgreSQL thay vì SQLite", 3)
body(
    doc,
    "Yêu cầu môn học nêu SQLite như công cụ lưu trữ quen thuộc trên Android. Với MIRA, nhóm chọn "
    "PostgreSQL đặt tại máy chủ vì ba lý do kỹ thuật:",
    first_line=False,
)
bullet(doc, "Dữ liệu phải dùng chung giữa nhiều thiết bị và không được mất khi gỡ ứng dụng; "
            "SQLite chỉ nằm trong một máy.")
bullet(doc, "Mô hình ngôn ngữ cần khóa API bí mật, nếu gọi trực tiếp từ điện thoại thì khóa sẽ "
            "lộ trong tệp APK.")
bullet(doc, "Các ràng buộc phức tạp (unique, check, khóa ngoại, giao dịch) và việc nâng cấp lược đồ "
            "có kiểm soát cần một hệ quản trị đầy đủ.")
note_box(
    doc,
    "Đối chiếu:",
    "Các thao tác CRUD vẫn được hiện thực đầy đủ (tạo, đọc, cập nhật, xóa hội thoại và tin nhắn), "
    "chỉ khác là chúng đi qua API có xác thực thay vì gọi trực tiếp SQLite. Nếu giảng viên yêu cầu "
    "minh chứng SQLite, nhóm có thể bổ sung bộ nhớ đệm cục bộ bằng Room cho danh sách hội thoại.",
)

# 3.4
heading(doc, "3.4. Hiện thực các màn hình chức năng", 2)
body(
    doc,
    "Phần này đi qua từng màn hình theo đúng luồng sử dụng, kèm ảnh chụp từ thiết bị thật "
    "(TECNO LI7, Android 15) và các đoạn mã tiêu biểu."
)

heading(doc, "3.4.1. Màn hình đăng nhập và đăng ký", 3)
body(
    doc,
    "Màn hình đăng nhập gồm email, mật khẩu và nút đăng nhập, có liên kết sang màn hình tạo tài khoản. "
    "Khi đăng nhập thành công, ứng dụng nhận access token và refresh token, lưu cả hai vào "
    "EncryptedSharedPreferences rồi chuyển sang màn hình chat."
)
figure(doc, "s-00-login.png", "Hình 3.3. Màn hình đăng nhập", width_cm=6.8)
body(
    doc,
    "Access token có thời gian sống ngắn. Khi máy chủ trả về 401, một bộ xác thực tự động dùng "
    "refresh token để lấy cặp token mới rồi gửi lại yêu cầu, nhờ vậy người dùng không bị đăng xuất "
    "giữa phiên. Nếu refresh token đã bị thu hồi, ứng dụng xóa phiên và quay về màn hình đăng nhập."
)

heading(doc, "3.4.2. Màn hình chat – màn hình gốc", 3)
body(
    doc,
    "Sau khi đăng nhập, người dùng vào thẳng màn hình chat. Trạng thái rỗng hiển thị lời chào theo "
    "tên người dùng, ba thẻ gợi ý câu hỏi, ô nhập và thanh công cụ chứa tiêu đề hội thoại, "
    "mức suy luận và nút tạo hội thoại mới."
)
figure(doc, "s-01-home.png", "Hình 3.4. Màn hình chat ở trạng thái rỗng", width_cm=6.8)
body(
    doc,
    "Hội thoại được tạo một cách lười (lazy): người dùng có thể mở màn hình chat mà chưa cần tạo "
    "hội thoại, chỉ khi gửi tin nhắn đầu tiên thì hội thoại mới được tạo. Nhờ vậy không sinh ra "
    "các hội thoại rỗng."
)
code_block(doc, grab(
    "android/app/src/main/java/com/mira/app/ChatActivity.java",
    "private void createConversationThenSend(",
    24,
))
caption(doc, "Mã 3.1. Tạo hội thoại trước khi gửi tin nhắn đầu tiên")

body(
    doc,
    "Để giao diện phản hồi tức thì, ứng dụng hiển thị câu hỏi của người dùng ngay khi bấm gửi "
    "(bong bóng tạm), sau đó thay bằng dữ liệu thật khi máy chủ trả lời. Yêu cầu gửi kèm khóa "
    "idempotency để nếu người dùng bấm lại, máy chủ trả về đúng kết quả cũ thay vì tạo tin nhắn mới."
)
code_block(doc, grab(
    "android/app/src/main/java/com/mira/app/ChatActivity.java",
    "private void dispatchSend(",
    26,
))
caption(doc, "Mã 3.2. Gửi tin nhắn với khóa idempotency và bong bóng tạm")

heading(doc, "3.4.3. Hiển thị câu trả lời theo Markdown", 3)
body(
    doc,
    "Câu trả lời của mô hình chứa Markdown nhẹ: tiêu đề, chữ đậm, danh sách và khối mã. Thay vì "
    "hiển thị nguyên văn các ký hiệu, ứng dụng phân tích văn bản thành các khối rồi áp dụng span "
    "của Android để trình bày. Nhờ vậy câu trả lời dễ đọc hơn nhiều so với một đoạn văn phẳng."
)
figure(doc, "s-02-chat-answer.png", "Hình 3.5. Câu trả lời với tiêu đề, chữ đậm và danh sách", width_cm=6.8)
figure(doc, "s-08-code-block.png", "Hình 3.6. Khối mã Java được trình bày bằng phông đơn cách", width_cm=6.8)
body(
    doc,
    "Bộ dựng văn bản giữ toàn bộ câu trả lời trong một TextView duy nhất. Cách này giữ nguyên "
    "cơ chế tái sử dụng view của RecyclerView và cho phép hiệu ứng đánh máy chạy trên chính văn bản "
    "đã định dạng."
)
code_block(doc, grab(
    "android/app/src/main/java/com/mira/app/ui/RichText.java",
    "public static CharSequence render(",
    28,
))
caption(doc, "Mã 3.3. Dựng câu trả lời có định dạng từ Markdown")

heading(doc, "3.4.4. Ngăn lịch sử hội thoại", 3)
body(
    doc,
    "Ngăn lịch sử mở từ biểu tượng menu, gồm ô tìm kiếm, danh sách hội thoại gần đây và thông tin "
    "tài khoản ở chân trang. Mỗi dòng hiển thị tiêu đề và thời điểm cập nhật: hội thoại trong vòng "
    "một giờ hiện dạng tương đối (“Updated 27 min ago”), các hội thoại cũ hơn hiện ngày giờ cụ thể."
)
figure(doc, "s-04-drawer.png", "Hình 3.7. Ngăn lịch sử với ô tìm kiếm và thời gian tương đối", width_cm=6.8)
body(
    doc,
    "Ô tìm kiếm lọc ngay trên danh sách đã tải, không gọi thêm máy chủ. Người dùng cũng có thể "
    "vuốt một dòng sang phải để xóa hội thoại; thao tác này hiện dải màu cảnh báo kèm biểu tượng "
    "thùng rác và yêu cầu xác nhận trước khi xóa."
)
code_block(doc, grab(
    "android/app/src/main/java/com/mira/app/ChatActivity.java",
    "private void applyConversationFilter()",
    24,
))
caption(doc, "Mã 3.4. Lọc hội thoại theo tiêu đề ngay trên thiết bị")
note_box(
    doc,
    "Ghi chú kỹ thuật:",
    "Không hỗ trợ vuốt sang trái trong ngăn kéo, vì thao tác đó trùng với cử chỉ đóng ngăn kéo của "
    "DrawerLayout; trình xử lý vuốt sẽ không bao giờ nhận được sự kiện.",
)

heading(doc, "3.4.5. Tạo lại câu trả lời (Regenerate)", 3)
body(
    doc,
    "Nếu câu trả lời chưa vừa ý, người dùng bấm nút tạo lại ở chân mỗi câu trả lời. Máy chủ giữ "
    "nguyên bản ghi phản hồi, thay nội dung tin nhắn trợ lý bằng câu trả lời mới và ghi thêm một "
    "lần thử. Nếu mô hình lỗi, câu trả lời cũ được giữ nguyên và ứng dụng thông báo cho người dùng."
)
code_block(doc, grab(
    "backend/src/main/java/com/mira/mira_backend/service/MessageTransactionService.java",
    "public PendingMessage beginRegenerate(",
    30,
))
caption(doc, "Mã 3.5. Kiểm tra trạng thái trước khi tạo lại câu trả lời")

heading(doc, "3.4.6. Bộ nhớ phong cách giao tiếp", 3)
body(
    doc,
    "Màn hình bộ nhớ cho phép người dùng chọn năm khía cạnh: độ sâu giải thích, giọng điệu, "
    "ví dụ, định dạng và trình tự giảng giải. Mỗi lựa chọn được gửi lên máy chủ kèm số phiên bản "
    "hiện tại để tránh ghi đè khi hai thiết bị cùng sửa (kiểm soát lạc hậu lạc hậu – optimistic "
    "concurrency control). Công tắc phía trên bật/tắt việc áp dụng bộ nhớ cho tin nhắn mới."
)
figure(doc, "s-05-memory.png", "Hình 3.8. Màn hình bộ nhớ phong cách giao tiếp", width_cm=6.8)
body(
    doc,
    "Bộ nhớ chỉ gồm các giá trị thuộc danh sách cho phép, không lưu tên, tuổi, sức khỏe, tài chính "
    "hay định danh cá nhân. Sở thích do người dùng nói rõ được lưu ngay, còn sở thích suy luận phải "
    "chờ người dùng xác nhận. Người dùng có thể xóa toàn bộ bộ nhớ bất cứ lúc nào."
)

heading(doc, "3.4.7. Màn hình cài đặt", 3)
body(
    doc,
    "Màn hình cài đặt gồm thông tin tài khoản, tên hiển thị, lối vào bộ nhớ, chế độ sáng/tối, "
    "màu động theo hình nền (Android 12 trở lên), thông tin ứng dụng và nút đăng xuất. "
    "Tên hiển thị được lưu cục bộ và dùng cho lời chào ở màn hình chat."
)
figure(doc, "s-06-settings.png", "Hình 3.9. Màn hình cài đặt", width_cm=6.8)
code_block(doc, grab(
    "android/app/src/main/java/com/mira/app/util/MiraTheme.java",
    "public static void apply(",
    16,
))
caption(doc, "Mã 3.6. Áp dụng màu động khi người dùng bật tùy chọn")

heading(doc, "3.4.8. Màn hình giới thiệu và quyền riêng tư", 3)
body(
    doc,
    "Màn hình giới thiệu trình bày phiên bản, loại bản dựng, địa chỉ máy chủ đang kết nối và một "
    "khối giải thích ngắn về quyền riêng tư: bộ nhớ giữ gì, không bao giờ trích xuất gì, và cách xóa."
)
figure(doc, "s-07-about.png", "Hình 3.10. Màn hình giới thiệu và quyền riêng tư", width_cm=6.8)

heading(doc, "3.4.9. Giao diện trên máy tính bảng", 3)
body(
    doc,
    "Khi thiết bị có chiều rộng nhỏ nhất từ 600dp trở lên, ngăn lịch sử chuyển thành cột cố định "
    "bên trái và phần chat nằm bên phải; biểu tượng menu và nút đóng ngăn kéo được ẩn đi. "
    "Trên điện thoại, giao diện giữ nguyên dạng ngăn kéo trượt."
)
figure(doc, "09-tablet.png", "Hình 3.11. Giao diện dạng cột trên máy tính bảng", width_cm=11.5)

# 3.5
heading(doc, "3.5. Xử lý lỗi, độ tin cậy và bảo mật", 2)

heading(doc, "3.5.1. Chống trùng lặp bằng Idempotency-Key", 3)
body(
    doc,
    "Mỗi yêu cầu gửi tin, thử lại hoặc tạo lại đều kèm một khóa duy nhất. Máy chủ lưu khóa cùng "
    "phản hồi; nếu cùng khóa được gửi lại, máy chủ trả về kết quả đã có thay vì gọi mô hình lần nữa. "
    "Nếu cùng khóa nhưng nội dung khác, máy chủ trả lỗi 409 để tránh nhầm lẫn."
)

heading(doc, "3.5.2. Vòng đời phản hồi và giới hạn số lần thử", 3)
body(
    doc,
    "Mỗi phản hồi AI đi qua các trạng thái PENDING, COMPLETED, FAILED hoặc UNKNOWN. Khi mô hình "
    "không phản hồi kịp, phản hồi được ghi nhận là UNKNOWN thay vì báo lỗi chắc chắn, vì không thể "
    "biết mô hình đã xử lý hay chưa. Số lần thử bị giới hạn ở ba cho mỗi phản hồi để tránh chi phí "
    "không kiểm soát."
)

heading(doc, "3.5.3. Thời gian chờ và khởi động nguội", 3)
body(
    doc,
    "Máy chủ miễn phí trên Render sẽ ngủ sau một thời gian không có truy cập, lần gọi đầu tiên có "
    "thể mất gần một phút. Ứng dụng đặt thời gian chờ kết nối 15 giây, đọc 90 giây và hiển thị "
    "trạng thái đang xử lý để người dùng biết hệ thống vẫn đang làm việc."
)

heading(doc, "3.5.4. Bảo mật", 3)
body(
    doc,
    "Ngoài JWT và Argon2id, máy chủ còn giới hạn tần suất gửi tin theo tài khoản, thu hồi toàn bộ "
    "phiên khi phát hiện refresh token bị dùng lại, và không ghi nội dung hội thoại vào log. "
    "Ứng dụng không lưu mật khẩu, chỉ lưu token đã mã hóa trong EncryptedSharedPreferences."
)

# 3.6

heading(doc, "3.5.5. Gọi mô hình ngôn ngữ", 3)
body(
    doc,
    "Máy chủ không gọi thẳng một nhà cung cấp cụ thể mà đi qua giao diện AIProvider. Lớp này có hai "
    "cài đặt: DeepSeekAIProvider dùng trong môi trường thật và MockAIProvider dùng cho kiểm thử, "
    "nhờ vậy toàn bộ bài kiểm thử chạy được mà không cần mạng và không phát sinh chi phí.",
    first_line=False,
)
body(
    doc,
    "Trước khi gọi mô hình, máy chủ dựng ngữ cảnh gồm một thông điệp hệ thống mô tả vai trò của MIRA, "
    "tối đa mười tin nhắn gần nhất của hội thoại và một thông điệp hệ thống thứ hai chứa các sở thích "
    "phong cách đang bật. Câu trả lời trả về được lưu vào bảng message và gắn với bản ghi ai_response "
    "tương ứng."
)
body(
    doc,
    "Lỗi từ nhà cung cấp được phân loại thành các nhóm như hết thời gian, bị giới hạn tần suất, "
    "không khả dụng hoặc trả về nội dung không hợp lệ. Nhóm hết thời gian được ghi nhận là UNKNOWN "
    "thay vì FAILED để tránh kết luận sai rằng mô hình chưa xử lý. Giao diện hiện chưa dùng truyền "
    "phát trực tiếp (streaming); câu trả lời về trọn vẹn rồi được hiển thị dần bằng hiệu ứng đánh máy "
    "ở phía ứng dụng, nhờ đó giữ được cảm giác phản hồi nhanh mà máy chủ vẫn đơn giản."
)

heading(doc, "3.6. Kiểm thử và kết quả", 2)
body(
    doc,
    "Dự án duy trì ba tầng kiểm thử. Bảng 3.5 tóm tắt số lượng và phạm vi.",
    first_line=False,
)
table(
    doc,
    ["Tầng kiểm thử", "Số lượng", "Phạm vi"],
    [
        ["Máy chủ (JUnit 5 + Testcontainers)", "131", "Xác thực, hội thoại, tin nhắn, retry/regenerate, "
                                                      "bộ nhớ, bảo mật, độ trễ"],
        ["Ứng dụng – kiểm thử đơn vị", "37", "Định dạng Markdown, bộ dựng văn bản, lưu token, "
                                             "xử lý phiên"],
        ["Ứng dụng – kiểm thử trên thiết bị", "7", "Luồng API thật, bong bóng đang xử lý, adapter"],
    ],
    [5.2, 2.4, 8.2],
)
caption(doc, "Bảng 3.5. Các bộ kiểm thử của dự án")
body(
    doc,
    "Toàn bộ kiểm thử máy chủ chạy trên PostgreSQL thật trong Docker, không phụ thuộc mạng. "
    "Ba pipeline GitHub Actions đều đạt trạng thái xanh trên phiên bản mã nguồn hiện tại; "
    "bước lint của Android báo không có lỗi và không có tài nguyên thừa."
)

# 3.7
heading(doc, "3.7. Đối chiếu với yêu cầu của môn học", 2)
body(
    doc,
    "Bảng 3.6 đối chiếu sản phẩm với các tiêu chí chấm điểm đã nêu, kèm vị trí minh chứng.",
    first_line=False,
)
table(
    doc,
    ["Tiêu chí", "Minh chứng trong sản phẩm"],
    [
        ["Giao diện (2,5 điểm)",
         "Material 3, bố cục chat hiện đại, ngăn lịch sử, màn hình bộ nhớ và cài đặt; "
         "hỗ trợ sáng/tối và màu động (Hình 3.3 – 3.11)"],
        ["Xử lý chức năng (3,0 điểm)",
         "CRUD hội thoại và tin nhắn qua API có xác thực; tạo/xóa/sửa bộ nhớ; điều hướng bằng Intent; "
         "không có lỗi crash trong quá trình kiểm thử"],
        ["Tính sáng tạo (1,0 điểm)",
         "Trợ lý AI theo ngữ cảnh, bộ nhớ phong cách có kiểm soát phiên bản, tạo lại câu trả lời, "
         "tìm kiếm, chế độ tối và màu động"],
        ["Báo cáo (1,5 điểm)",
         "Chương 3 mô tả kiến trúc, sơ đồ dữ liệu, mã nguồn tiêu biểu và kết quả kiểm thử"],
        ["Thuyết trình (2,0 điểm)",
         "Sản phẩm chạy trên thiết bị thật, có kịch bản demo: đăng nhập, chat, tạo lại, bộ nhớ, cài đặt"],
    ],
    [4.4, 11.4],
)
caption(doc, "Bảng 3.6. Đối chiếu sản phẩm với tiêu chí chấm điểm")

# 3.8
heading(doc, "3.8. Tổng kết chương", 2)
body(
    doc,
    "Chương này đã trình bày cách MIRA được cài đặt từ giao diện đến máy chủ: kiến trúc hai tầng, "
    "mười một bảng dữ liệu với các ràng buộc toàn vẹn, tám màn hình chức năng cùng các đoạn mã "
    "tiêu biểu, cơ chế chống trùng lặp và bảo mật, và kết quả kiểm thử. Những nội dung này là cơ sở "
    "để chương kết luận đánh giá ưu, nhược điểm và hướng phát triển của sản phẩm."
)

doc.save(OUT)
print("saved", OUT)
