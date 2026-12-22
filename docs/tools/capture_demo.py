#!/usr/bin/env python3
"""真实驱动命令行客户端，保存带输入回显的演示记录，并渲染为终端风格截图。

说明：运行环境没有伪终端设备，客户端在非交互模式下通过环境变量 LABRES_CLI_ECHO=true
回显输入（口令显示为 ******），实际请求仍由真实服务端处理，输出为真实运行结果。
"""
import os
import subprocess
import time
from datetime import datetime, timedelta
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "docs" / "evidence"
SHOTS = ROOT / "docs" / "screenshots"
JAR = ROOT / "target" / "lab-reservation.jar"
MYSQL = ["mysql", "-h127.0.0.1", "-P3306", "-uroot"]
FONT_PATH = "/usr/share/fonts/google-noto-sans-mono-cjk-vf-fonts/NotoSansMonoCJK-VF.ttc"
TITLE_FONT_PATH = "/usr/share/fonts/google-noto-sans-cjk-fonts/NotoSansCJK-Regular.ttc"


def init_db(extra_sql=None):
    env = os.environ.copy()
    env["MYSQL_PWD"] = "123456"
    with open(ROOT / "sql" / "init.sql", "rb") as f:
        subprocess.run(MYSQL, stdin=f, cwd=ROOT, env=env, check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    if extra_sql:
        subprocess.run(MYSQL + ["-D", "labres", "-e", extra_sql], cwd=ROOT, env=env, check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def run_client(inputs):
    env = os.environ.copy()
    env["LANG"] = "C.UTF-8"
    env["LABRES_CLI_ECHO"] = "true"
    port = os.environ.get("LABRES_DEMO_PORT", "9527")
    cmd = ["java", "-cp", str(JAR), "edu.cjsy.labres.client.ClientMain", "127.0.0.1", port]
    payload = "".join(line + "\n" for line in inputs)
    proc = subprocess.run(cmd, input=payload, capture_output=True, text=True, cwd=ROOT, env=env, timeout=60)
    if proc.returncode != 0:
        raise RuntimeError(f"客户端异常退出：{proc.returncode}\n{proc.stderr}")
    return (proc.stdout + proc.stderr).replace("\r\n", "\n")


def wrap_lines(text, font, max_width):
    wrapped = []
    for raw in text.split("\n"):
        raw = raw.rstrip()
        if raw == "":
            wrapped.append("")
            continue
        line = ""
        for ch in raw:
            if font.getlength(line + ch) > max_width and line:
                wrapped.append(line)
                line = ch
            else:
                line += ch
        wrapped.append(line)
    while wrapped and wrapped[-1] == "":
        wrapped.pop()
    return wrapped


def render(text, out_png, title):
    font_size = 15
    line_height = 23
    width = 1280
    body_pad_x = 22
    body_pad_y = 18
    bar_h = 38
    font = ImageFont.truetype(FONT_PATH, font_size)
    title_font = ImageFont.truetype(FONT_PATH, 13)
    max_text_width = width - body_pad_x * 2
    lines = wrap_lines(text, font, max_text_width)
    height = bar_h + body_pad_y * 2 + line_height * len(lines) + 6
    img = Image.new("RGB", (width, height), "#0D1117")
    draw = ImageDraw.Draw(img)
    # 标题栏
    draw.rectangle([0, 0, width, bar_h], fill="#161B22")
    draw.ellipse([16, 12, 28, 24], fill="#FF5F56")
    draw.ellipse([36, 12, 48, 24], fill="#FFBD2E")
    draw.ellipse([56, 12, 68, 24], fill="#27C93F")
    title_w = title_font.getlength(title)
    draw.text(((width - title_w) / 2, 11), title, font=title_font, fill="#8B949E")
    y = bar_h + body_pad_y
    for line in lines:
        color = "#E6EDF3"
        stripped = line.strip()
        if stripped.startswith("[成功]"):
            color = "#7EE787"
        elif stripped.startswith("[失败]") or stripped.startswith("[错误]") or "失败" in stripped[:12]:
            color = "#FF7B72"
        elif stripped.startswith("---") or stripped.startswith("==="):
            color = "#79C0FF"
        elif stripped.startswith("当前用户："):
            color = "#D2A8FF"
        elif stripped.startswith("提示："):
            color = "#A5D6FF"
        elif stripped.startswith("预约号") or stripped.startswith("编号 |") or stripped.startswith("流水号") \
                or stripped.startswith("设备 #") or stripped.startswith("维护记录") or stripped.startswith("#"):
            color = "#C9D1D9"
        draw.text((body_pad_x, y), line, font=font, fill=color)
        y += line_height
    img.save(out_png)
    print(f"saved {out_png} ({width}x{height}, {len(lines)} lines)")


def main():
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    SHOTS.mkdir(parents=True, exist_ok=True)
    tomorrow = time.strftime("%Y-%m-%d", time.localtime(time.time() + 86400))
    now = datetime.now().replace(microsecond=0)
    fmt = "%Y-%m-%d %H:%M:%S"
    started = (now - timedelta(hours=2)).strftime(fmt)
    due = (now - timedelta(minutes=50)).strftime(fmt)
    created = now.strftime(fmt)
    overdue_sql = (
        "INSERT INTO reservation (user_id, equipment_id, start_time, end_time, status, checked_in_at, "
        f"returned_at, created_at) VALUES (4, 3, '{started}', '{due}', 'IN_USE', '{started}', NULL, '{created}');"
    )

    scenarios = [
        (
            "demo_student_reserve", "终端 1 — 学生预约流程（student01）",
            "screenshot_student_reserve.png", None,
            ["1", "student01", "123456", "1", "2", "1", "1", "1", "3", "2",
             "4", "1", f"{tomorrow} 10:00", f"{tomorrow} 12:00", "5", "9", "0"],
        ),
        (
            "demo_student_conflict", "终端 2 — 时段冲突与取消预约（student02）",
            "screenshot_student_conflict.png", None,
            ["1", "student02", "123456", "4", "2", f"{tomorrow} 09:30", f"{tomorrow} 10:30",
             "4", "1", f"{tomorrow} 10:00", f"{tomorrow} 11:00", "6", "4", "5", "9", "0"],
        ),
        (
            "demo_admin_credit", "终端 3 — 管理员用户与信用分管理（admin）",
            "screenshot_admin_credit.png", None,
            ["1", "admin", "admin123", "10", "11", "5", "-10", "预约提醒扣分", "12", "5", "13", "0"],
        ),
        (
            "demo_admin_equipment", "终端 4 — 管理员设备与维护时段管理（admin）",
            "screenshot_admin_equipment.png", None,
            ["1", "admin", "admin123", "5", "TAB-B201-03", "绘图板", "外设", "2", "3",
             "8", "6", f"{tomorrow} 14:00", f"{tomorrow} 16:00", "例行校准", "9", "4", "13", "0"],
        ),
        (
            "demo_student_return", "终端 5 — 归还逾期设备与信用分结算（student01）",
            "screenshot_student_return.png",
            overdue_sql,
            ["1", "student01", "123456", "5", "8", "4", "5", "9", "0"],
        ),
    ]

    for name, title, png, extra_sql, inputs in scenarios:
        init_db(extra_sql)
        text = run_client(inputs)
        txt_path = EVIDENCE / f"{name}.txt"
        txt_path.write_text(text, encoding="utf-8")
        print(f"captured {txt_path} ({len(text)} chars)")
        render(text, SHOTS / png, title)


if __name__ == "__main__":
    main()
