"""Draws the two Chapter 3 figures (architecture + ERD) with Pillow."""
import os
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(__file__)
OUT = os.path.join(HERE, "img")
os.makedirs(OUT, exist_ok=True)

FONT_REG = r"C:\Windows\Fonts\segoeui.ttf"
FONT_BOLD = r"C:\Windows\Fonts\segoeuib.ttf"

INK = (31, 36, 48)
MUTED = (90, 98, 115)
PURPLE = (91, 52, 201)
CARD = (244, 241, 255)
EDGE = (201, 188, 242)


def font(size, bold=False):
    return ImageFont.truetype(FONT_BOLD if bold else FONT_REG, size)


def box(draw, x, y, w, h, title, lines, pad=18):
    draw.rounded_rectangle([x, y, x + w, y + h], radius=18, fill=CARD,
                           outline=EDGE, width=3)
    draw.text((x + w / 2, y + pad), title, font=font(26, True), fill=INK,
              anchor="ma")
    body = "\n".join(lines)
    draw.multiline_text((x + w / 2, y + pad + 40), body, font=font(19),
                        fill=MUTED, anchor="ma", align="center", spacing=8)


def arrow(draw, start, end, label=None):
    draw.line([start, end], fill=PURPLE, width=3)
    ex, ey = end
    sx, sy = start
    if ex > sx:
        draw.polygon([(ex, ey), (ex - 14, ey - 8), (ex - 14, ey + 8)], fill=PURPLE)
    else:
        draw.polygon([(ex, ey), (ex + 14, ey - 8), (ex + 14, ey + 8)], fill=PURPLE)
    if label:
        mx, my = (sx + ex) / 2, (sy + ey) / 2
        draw.text((mx, my - 12), label, font=font(18), fill=PURPLE, anchor="mb")


def architecture():
    img = Image.new("RGB", (1700, 640), "white")
    d = ImageDraw.Draw(img)

    box(d, 40, 170, 500, 300, "Ứng dụng Android", [
        "Java, Material 3",
        "ViewBinding, RecyclerView",
        "Retrofit 3 + OkHttp 5",
        "EncryptedSharedPreferences",
    ])
    box(d, 600, 170, 500, 300, "Máy chủ Spring Boot", [
        "Java 21, Spring Boot 4.1.2",
        "Controller → Service → Repository",
        "JWT HS256, Argon2id",
        "Flyway migrations",
    ])
    box(d, 1160, 170, 500, 300, "PostgreSQL (Neon)", [
        "11 bảng nghiệp vụ",
        "Ràng buộc unique / check",
        "Dữ liệu người dùng",
        "Sao lưu tự động",
    ])

    arrow(d, (540, 320), (596, 320), "HTTPS / JSON")
    arrow(d, (1100, 320), (1156, 320), "JDBC")

    d.text((850, 545), "Mọi thao tác đọc/ghi đều đi qua API có xác thực; ứng dụng "
                       "không lưu cơ sở dữ liệu cục bộ.",
           font=font(19), fill=MUTED, anchor="mm")

    img.save(os.path.join(OUT, "fig-architecture.png"))


def erd():
    img = Image.new("RGB", (2040, 860), "white")
    d = ImageDraw.Draw(img)

    w, h = 360, 200
    top = 90
    xs = [40, 430, 820, 1210, 1600]

    box(d, xs[0], top, w, h, "user_account", [
        "id (PK)", "email (unique)", "password_hash", "created_at"])
    box(d, xs[1], top, w, h, "conversation", [
        "id (PK)", "user_id (FK)", "title", "updated_at"])
    box(d, xs[2], top, w, h, "message", [
        "id (PK)", "conversation_id (FK)", "role, content", "created_at"])
    box(d, xs[3], top, w, h, "ai_response", [
        "id (PK)", "user_message_id (unique)", "assistant_message_id (FK)",
        "status, operation"])
    box(d, xs[4], top, w, h, "ai_processing_attempt", [
        "id (PK)", "response_id (FK)", "attempt_number", "outcome, error_category"])

    box(d, xs[0], 470, w, h, "user_session", [
        "id (PK)", "user_id (FK)", "refresh_token_hash", "revoked_at"])
    box(d, xs[1], 470, w, h, "user_style_profile", [
        "user_id (PK, FK)", "version (OCC)", "profile (JSONB)", "enabled"])

    chain_y = top + h / 2
    for index in range(4):
        arrow(d, (xs[index] + w, chain_y), (xs[index + 1], chain_y))

    arrow(d, (xs[0] + w / 2, top + h), (xs[0] + w / 2, 470))
    arrow(d, (xs[0] + w, top + h - 40), (xs[1] + w / 2, 470 + 20))

    for index in range(4):
        mid = (xs[index] + w + xs[index + 1]) / 2
        text = "1..1" if index == 2 else "1..n"
        d.text((mid, chain_y - 22), text, font=font(18), fill=PURPLE,
               anchor="mb")

    d.text((xs[0] + w / 2 + 14, top + h + 40), "1..n", font=font(18),
           fill=PURPLE, anchor="mb")
    d.text((xs[0] + w + 20, top + h + 86), "1..1", font=font(18),
           fill=PURPLE, anchor="mb")

    img.save(os.path.join(OUT, "fig-erd.png"))


architecture()
erd()
print("figures written")
