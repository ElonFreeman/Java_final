#!/usr/bin/env python3
"""生成 Java 课程设计六个交付环节对应的 Word 文档。"""
from pathlib import Path
import re

from PIL import Image
from docx import Document
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "deliverables"
DIAGRAMS = ROOT / "docs" / "diagrams"
SHOTS = ROOT / "docs" / "screenshots"
REPORT = ROOT / "250223101156_张浩_实验室设备预约与管理系统.docx"
OUT_DIR.mkdir(exist_ok=True)


def load_report_tables():
    doc = Document(str(REPORT))
    return [[[c.text.strip() for c in row.cells] for row in t.rows] for t in doc.tables]


REPORT_TABLES = load_report_tables()


def parse_tests():
    records = []
    for path in sorted((ROOT / "src" / "test" / "java").rglob("*Test.java")):
        lines = path.read_text(encoding="utf-8").splitlines()
        pending_test = False
        pending_display = ""
        for line in lines:
            s = line.strip()
            if s.startswith("@Test"):
                pending_test = True
                continue
            m = re.match(r'@DisplayName\("([^"]+)"\)', s)
            if m:
                pending_display = m.group(1)
                continue
            m = re.match(r"void\s+(\w+)\s*\(", s)
            if m and pending_test:
                records.append((path.stem, pending_display, m.group(1)))
                pending_test = False
                pending_display = ""
    unit = sorted([r for r in records if r[1].startswith("UT-")], key=lambda x: x[1])
    integ = sorted([r for r in records if r[1].startswith("IT-")], key=lambda x: x[1])
    return unit, integ


UNIT_TESTS, INTEGRATION_TESTS = parse_tests()


class Builder:
    def __init__(self, header_text):
        self.doc = Document()
        self._setup()
        self._header(header_text)

    # ------------------------------------------------------------ 基础设置
    def _setup(self):
        sec = self.doc.sections[0]
        sec.page_width = Cm(21.0)
        sec.page_height = Cm(29.7)
        sec.left_margin = Cm(2.5)
        sec.right_margin = Cm(2.5)
        sec.top_margin = Cm(1.9)
        sec.bottom_margin = Cm(1.8)
        sec.header_distance = Cm(0.9)
        sec.footer_distance = Cm(0.9)

        def set_font(style_name, east, ascii_font, size, bold=False, color=None):
            st = self.doc.styles[style_name]
            st.font.name = ascii_font
            st.font.size = Pt(size)
            st.font.bold = bold
            if color:
                st.font.color.rgb = RGBColor.from_string(color)
            rpr = st.element.get_or_add_rPr()
            rfonts = rpr.find(qn("w:rFonts"))
            if rfonts is None:
                rfonts = OxmlElement("w:rFonts")
                rpr.append(rfonts)
            rfonts.set(qn("w:eastAsia"), east)
            rfonts.set(qn("w:ascii"), ascii_font)
            rfonts.set(qn("w:hAnsi"), ascii_font)

        set_font("Normal", "宋体", "Times New Roman", 10.5)
        normal = self.doc.styles["Normal"].paragraph_format
        normal.line_spacing = 1.45
        normal.space_before = Pt(0)
        normal.space_after = Pt(2)
        set_font("Heading 1", "黑体", "Arial", 16, True, "1F3864")
        set_font("Heading 2", "黑体", "Arial", 13, True, "1F3864")
        set_font("Heading 3", "黑体", "Arial", 11.5, True, "222222")
        for name in ["Heading 1", "Heading 2", "Heading 3"]:
            pf = self.doc.styles[name].paragraph_format
            pf.keep_with_next = True
            pf.line_spacing = 1.2
            pf.space_before = Pt(10 if name == "Heading 1" else 8)
            pf.space_after = Pt(4 if name == "Heading 1" else 3)
        self.doc.core_properties.author = "张浩"
        self.doc.core_properties.last_modified_by = "张浩"
        self.doc.core_properties.comments = ""

    def _header(self, header_text):
        sec = self.doc.sections[0]
        sec.different_first_page_header_footer = True
        hp = sec.header.paragraphs[0]
        hp.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        r = hp.add_run(header_text)
        r.font.size = Pt(8.5)
        r.font.color.rgb = RGBColor.from_string("7F7F7F")
        r.font.name = "宋体"
        r._element.get_or_add_rPr()
        pPr = hp._p.get_or_add_pPr()
        pbdr = OxmlElement("w:pBdr")
        bottom = OxmlElement("w:bottom")
        bottom.set(qn("w:val"), "single")
        bottom.set(qn("w:sz"), "4")
        bottom.set(qn("w:space"), "2")
        bottom.set(qn("w:color"), "BFBFBF")
        pbdr.append(bottom)
        pPr.append(pbdr)

        fp = sec.footer.paragraphs[0]
        fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
        def footer_run(text=None):
            r = fp.add_run(text if text is not None else "")
            r.font.size = Pt(8.5)
            r.font.color.rgb = RGBColor.from_string("7F7F7F")
            return r

        footer_run("第 ")
        r_begin = footer_run()
        begin = OxmlElement("w:fldChar")
        begin.set(qn("w:fldCharType"), "begin")
        r_begin._r.append(begin)
        r_instr = footer_run()
        instr = OxmlElement("w:instrText")
        instr.set(qn("xml:space"), "preserve")
        instr.text = "PAGE"
        r_instr._r.append(instr)
        r_sep = footer_run()
        sep = OxmlElement("w:fldChar")
        sep.set(qn("w:fldCharType"), "separate")
        r_sep._r.append(sep)
        footer_run("1")
        r_end = footer_run()
        end = OxmlElement("w:fldChar")
        end.set(qn("w:fldCharType"), "end")
        r_end._r.append(end)
        footer_run(" 页")

    # ------------------------------------------------------------ 文本
    def rich(self, paragraph, text, size=None, bold=False, color=None):
        bold_on = False
        code_on = False
        buf = []

        def flush():
            if not buf:
                return
            chunk = "".join(buf)
            buf.clear()
            run = paragraph.add_run(chunk)
            run.bold = bold or bold_on
            if size:
                run.font.size = Pt(size)
            if color:
                run.font.color.rgb = RGBColor.from_string(color)
            if code_on:
                run.font.name = "Consolas"
                rpr = run._element.get_or_add_rPr()
                rfonts = rpr.find(qn("w:rFonts"))
                if rfonts is None:
                    rfonts = OxmlElement("w:rFonts")
                    rpr.append(rfonts)
                rfonts.set(qn("w:ascii"), "Consolas")
                rfonts.set(qn("w:hAnsi"), "Consolas")

        i = 0
        while i < len(text):
            if text.startswith("**", i):
                flush()
                bold_on = not bold_on
                i += 2
                continue
            if text[i] == "`":
                flush()
                code_on = not code_on
                i += 1
                continue
            if text[i] == "\n":
                flush()
                paragraph.add_run().add_break()
                i += 1
                continue
            buf.append(text[i])
            i += 1
        flush()

    def h1(self, text):
        p = self.doc.add_paragraph(text, style="Heading 1")
        pPr = p._p.get_or_add_pPr()
        pbdr = OxmlElement("w:pBdr")
        bottom = OxmlElement("w:bottom")
        bottom.set(qn("w:val"), "single")
        bottom.set(qn("w:sz"), "8")
        bottom.set(qn("w:space"), "3")
        bottom.set(qn("w:color"), "1F3864")
        pbdr.append(bottom)
        pPr.append(pbdr)
        return p

    def h2(self, text):
        return self.doc.add_paragraph(text, style="Heading 2")

    def h3(self, text):
        p = self.doc.add_paragraph()
        pf = p.paragraph_format
        pf.space_before = Pt(5)
        pf.space_after = Pt(2)
        pf.keep_with_next = True
        pf.line_spacing = 1.25
        r = p.add_run(text)
        r.bold = True
        r.font.size = Pt(11)
        r.font.name = "宋体"
        rpr = r._element.get_or_add_rPr()
        rfonts = rpr.find(qn("w:rFonts"))
        if rfonts is None:
            rfonts = OxmlElement("w:rFonts")
            rpr.append(rfonts)
        rfonts.set(qn("w:eastAsia"), "黑体")
        return p

    def para(self, text, indent=True, size=None, align=None, space_after=3, bold=False):
        p = self.doc.add_paragraph()
        pf = p.paragraph_format
        pf.line_spacing = 1.45
        pf.space_before = Pt(0)
        pf.space_after = Pt(space_after)
        if indent:
            pf.first_line_indent = Pt(21)
        if align:
            p.alignment = align
        self.rich(p, text, size=size, bold=bold)
        return p

    def bullet(self, text, level=0):
        p = self.doc.add_paragraph()
        pf = p.paragraph_format
        pf.line_spacing = 1.4
        pf.space_before = Pt(0)
        pf.space_after = Pt(1.5)
        pf.left_indent = Pt(21 + level * 14)
        pf.first_line_indent = Pt(-11)
        self.rich(p, "• " + text)
        return p

    def caption(self, text, kind="figure"):
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        pf = p.paragraph_format
        pf.line_spacing = 1.0
        if kind == "table":
            pf.space_before = Pt(5)
            pf.space_after = Pt(2)
            pf.keep_with_next = True
        else:
            pf.space_before = Pt(2)
            pf.space_after = Pt(7)
        r = p.add_run(text)
        r.bold = True
        r.font.size = Pt(9.5)
        r.font.name = "宋体"
        return p

    def page_break(self):
        self.doc.add_page_break()

    # ------------------------------------------------------------ 表格/代码/图
    def _shade(self, cell, fill):
        tc_pr = cell._tc.get_or_add_tcPr()
        shd = OxmlElement("w:shd")
        shd.set(qn("w:val"), "clear")
        shd.set(qn("w:color"), "auto")
        shd.set(qn("w:fill"), fill)
        tc_pr.append(shd)

    def _set_cell_borders(self, table, color="A6A6A6", sz="4"):
        tbl_pr = table._tbl.tblPr
        borders = OxmlElement("w:tblBorders")
        for edge in ["top", "left", "bottom", "right", "insideH", "insideV"]:
            el = OxmlElement(f"w:{edge}")
            el.set(qn("w:val"), "single")
            el.set(qn("w:sz"), sz)
            el.set(qn("w:space"), "0")
            el.set(qn("w:color"), color)
            borders.append(el)
        tbl_pr.append(borders)

    def _cell_text(self, cell, text, size, bold=False, align=WD_ALIGN_PARAGRAPH.LEFT, color=None):
        cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
        tc_pr = cell._tc.get_or_add_tcPr()
        mar = OxmlElement("w:tcMar")
        for edge, val in [("top", 45), ("bottom", 45), ("left", 90), ("right", 90)]:
            el = OxmlElement(f"w:{edge}")
            el.set(qn("w:w"), str(val))
            el.set(qn("w:type"), "dxa")
            mar.append(el)
        tc_pr.append(mar)
        p = cell.paragraphs[0]
        p.alignment = align
        pf = p.paragraph_format
        pf.space_before = Pt(0.5)
        pf.space_after = Pt(0.5)
        pf.line_spacing = 1.12
        for idx, line in enumerate(str(text).split("\n")):
            if idx > 0:
                p.add_run().add_break()
            self.rich(p, line, size=size, bold=bold, color=color)

    def table(self, headers, rows, widths=None, caption=None, font_size=8.8,
              header_size=8.8, aligns=None, header_fill="DCE6F1"):
        if caption:
            self.caption(caption, kind="table")
        n = len(headers)
        if widths is None:
            widths = [16.0 / n] * n
        assert len(widths) == n, (caption, len(widths), n)
        table = self.doc.add_table(rows=1 + len(rows), cols=n)
        table.style = self.doc.styles["Table Grid"]
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        table.autofit = False
        tbl_pr = table._tbl.tblPr
        layout = OxmlElement("w:tblLayout")
        layout.set(qn("w:type"), "fixed")
        tbl_pr.append(layout)
        tbl_w = tbl_pr.find(qn("w:tblW"))
        if tbl_w is None:
            tbl_w = OxmlElement("w:tblW")
            tbl_pr.append(tbl_w)
        tbl_w.set(qn("w:w"), str(int(sum(widths) * 567)))
        tbl_w.set(qn("w:type"), "dxa")
        self._set_cell_borders(table)
        grid_cols = table._tbl.tblGrid.findall(qn("w:gridCol"))
        for gc, w in zip(grid_cols, widths):
            gc.set(qn("w:w"), str(int(w * 567)))
        for ri, row in enumerate(table.rows):
            tr_pr = row._tr.get_or_add_trPr()
            tr_pr.append(OxmlElement("w:cantSplit"))
            if ri == 0:
                th = OxmlElement("w:tblHeader")
                th.set(qn("w:val"), "true")
                tr_pr.append(th)
        for ri in range(len(table.rows)):
            for ci in range(n):
                table.rows[ri].cells[ci].width = Cm(widths[ci])
        for ci, head in enumerate(headers):
            cell = table.rows[0].cells[ci]
            self._shade(cell, header_fill)
            self._cell_text(cell, head, header_size, bold=True, align=WD_ALIGN_PARAGRAPH.CENTER)
        for ri, row in enumerate(rows):
            for ci in range(n):
                cell = table.rows[ri + 1].cells[ci]
                align = WD_ALIGN_PARAGRAPH.LEFT
                if aligns and ci < len(aligns):
                    align = aligns[ci]
                self._cell_text(cell, row[ci] if ci < len(row) else "", font_size, align=align)
        spacer = self.doc.add_paragraph()
        spacer.paragraph_format.space_after = Pt(1)
        spacer.paragraph_format.line_spacing = 1.0
        r = spacer.add_run("")
        r.font.size = Pt(2)
        return table

    def code(self, text, caption=None, size=8.0):
        if caption:
            self.caption(caption, kind="table")
        lines = text.strip("\n").split("\n")
        table = self.doc.add_table(rows=1, cols=1)
        table.style = self.doc.styles["Table Grid"]
        table.alignment = WD_TABLE_ALIGNMENT.CENTER
        table.autofit = False
        tbl_pr = table._tbl.tblPr
        tbl_w = OxmlElement("w:tblW")
        tbl_w.set(qn("w:w"), str(int(16.0 * 567)))
        tbl_w.set(qn("w:type"), "dxa")
        tbl_pr.append(tbl_w)
        layout = OxmlElement("w:tblLayout")
        layout.set(qn("w:type"), "fixed")
        tbl_pr.append(layout)
        self._set_cell_borders(table, color="BFBFBF", sz="4")
        grid_col = table._tbl.tblGrid.find(qn("w:gridCol"))
        if grid_col is not None:
            grid_col.set(qn("w:w"), str(int(16.0 * 567)))
        cell = table.rows[0].cells[0]
        cell.width = Cm(16.0)
        self._shade(cell, "F5F7FA")
        tr_pr = table.rows[0]._tr.get_or_add_trPr()
        tr_pr.append(OxmlElement("w:cantSplit"))
        tc_pr = cell._tc.get_or_add_tcPr()
        mar = OxmlElement("w:tcMar")
        for edge, val in [("top", 70), ("bottom", 70), ("left", 100), ("right", 100)]:
            el = OxmlElement(f"w:{edge}")
            el.set(qn("w:w"), str(val))
            el.set(qn("w:type"), "dxa")
            mar.append(el)
        tc_pr.append(mar)
        p = cell.paragraphs[0]
        pf = p.paragraph_format
        pf.space_before = Pt(0)
        pf.space_after = Pt(0)
        pf.line_spacing = 1.0
        for i, line in enumerate(lines):
            if i > 0:
                p.add_run().add_break()
            run = p.add_run(line)
            run.font.size = Pt(size)
            run.font.name = "Consolas"
            rpr = run._element.get_or_add_rPr()
            rfonts = rpr.find(qn("w:rFonts"))
            if rfonts is None:
                rfonts = OxmlElement("w:rFonts")
                rpr.append(rfonts)
            rfonts.set(qn("w:ascii"), "Consolas")
            rfonts.set(qn("w:hAnsi"), "Consolas")
            rfonts.set(qn("w:eastAsia"), "宋体")
        spacer = self.doc.add_paragraph()
        spacer.paragraph_format.space_after = Pt(1)
        spacer.paragraph_format.line_spacing = 1.0
        spacer.add_run("").font.size = Pt(2)

    def figure(self, path, caption, max_width=15.2, max_height=19.8):
        w, h = Image.open(path).size
        width = min(max_width, max_height * w / h)
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        pf = p.paragraph_format
        pf.space_before = Pt(3)
        pf.space_after = Pt(1)
        pf.line_spacing = 1.0
        pf.keep_with_next = True
        p.add_run().add_picture(str(path), width=Cm(width))
        self.caption(caption, kind="figure")

    # ------------------------------------------------------------ 封面与检查表
    def cover(self, stage_tag, title, subtitle, info_rows, intro):
        for _ in range(2):
            self.doc.add_paragraph()
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r = p.add_run("Java 程序设计综合课程设计")
        r.bold = True
        r.font.size = Pt(12)
        r.font.color.rgb = RGBColor.from_string("595959")
        p2 = self.doc.add_paragraph()
        p2.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r2 = p2.add_run(stage_tag)
        r2.font.size = Pt(11)
        r2.font.color.rgb = RGBColor.from_string("2E75B6")
        for _ in range(2):
            self.doc.add_paragraph()
        pt = self.doc.add_paragraph()
        pt.alignment = WD_ALIGN_PARAGRAPH.CENTER
        pt.paragraph_format.space_after = Pt(6)
        rt = pt.add_run(title)
        rt.bold = True
        rt.font.size = Pt(26)
        rt.font.color.rgb = RGBColor.from_string("1F3864")
        rtf = rt._element.get_or_add_rPr()
        rf = OxmlElement("w:rFonts")
        rf.set(qn("w:eastAsia"), "黑体")
        rtf.append(rf)
        ps = self.doc.add_paragraph()
        ps.alignment = WD_ALIGN_PARAGRAPH.CENTER
        ps.paragraph_format.space_after = Pt(18)
        rs = ps.add_run(subtitle)
        rs.font.size = Pt(15)
        rs.font.color.rgb = RGBColor.from_string("404040")
        # 分隔线
        pl = self.doc.add_paragraph()
        pPr = pl._p.get_or_add_pPr()
        pbdr = OxmlElement("w:pBdr")
        bottom = OxmlElement("w:bottom")
        bottom.set(qn("w:val"), "single")
        bottom.set(qn("w:sz"), "12")
        bottom.set(qn("w:space"), "4")
        bottom.set(qn("w:color"), "1F3864")
        pbdr.append(bottom)
        pPr.append(pbdr)
        self.doc.add_paragraph()
        # 信息表
        tbl = self.doc.add_table(rows=len(info_rows), cols=2)
        tbl.alignment = WD_TABLE_ALIGNMENT.CENTER
        tbl.autofit = False
        widths = [3.2, 8.8]
        grid_cols = tbl._tbl.tblGrid.findall(qn("w:gridCol"))
        for gc, w in zip(grid_cols, widths):
            gc.set(qn("w:w"), str(int(w * 567)))
        for ri, (k, v) in enumerate(info_rows):
            c0, c1 = tbl.rows[ri].cells
            c0.width = Cm(widths[0])
            c1.width = Cm(widths[1])
            self._shade(c0, "EDF2F9")
            for cell, text, bold, align in [(c0, k, True, WD_ALIGN_PARAGRAPH.RIGHT),
                                            (c1, v, False, WD_ALIGN_PARAGRAPH.LEFT)]:
                cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
                pp = cell.paragraphs[0]
                pp.alignment = align
                pp.paragraph_format.space_before = Pt(3)
                pp.paragraph_format.space_after = Pt(3)
                rr = pp.add_run(text)
                rr.font.size = Pt(10.5)
                rr.bold = bold
        # 说明
        self.doc.add_paragraph()
        box = self.doc.add_table(rows=1, cols=1)
        box.alignment = WD_TABLE_ALIGNMENT.CENTER
        box.autofit = False
        cell = box.rows[0].cells[0]
        cell.width = Cm(12.0)
        self._shade(cell, "F7F9FC")
        self._set_cell_borders(box, color="A6C9E2", sz="6")
        pp = cell.paragraphs[0]
        pp.paragraph_format.space_before = Pt(5)
        pp.paragraph_format.space_after = Pt(5)
        pp.paragraph_format.line_spacing = 1.3
        rr = pp.add_run("文档说明：")
        rr.bold = True
        rr.font.size = Pt(9.5)
        rr.font.color.rgb = RGBColor.from_string("1F3864")
        rr2 = pp.add_run(intro)
        rr2.font.size = Pt(9.5)
        rr2.font.color.rgb = RGBColor.from_string("333333")
        for _ in range(2):
            self.doc.add_paragraph()
        pd = self.doc.add_paragraph()
        pd.alignment = WD_ALIGN_PARAGRAPH.CENTER
        rd = pd.add_run("2026 年 12 月")
        rd.font.size = Pt(11)
        rd.font.color.rgb = RGBColor.from_string("404040")
        self.doc.add_page_break()

    def selfcheck(self, rows):
        self.h1("本阶段交付自检")
        self.table(
            ["检查项", "评价要求", "本文档对应内容", "结论"],
            rows,
            widths=[3.0, 5.2, 6.2, 1.6],
            aligns=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
                    WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER],
            caption=None,
        )

    def save(self, path, title, subject):
        self.doc.core_properties.title = title
        self.doc.core_properties.subject = subject
        self.doc.save(str(path))
        print("saved", path.name)


def add_stage_index(b):
    """在每份阶段文档开头加一段简短的交付物说明。"""


# ================================================================ 阶段 1：架构设计
def build_doc1():
    b = Builder("Java 程序设计综合课程设计 · 阶段一 架构设计说明书")
    b.cover(
        "第 1 阶段交付文档",
        "系统架构设计说明书",
        "—— 实验室设备预约与管理系统",
        [
            ("项目名称", "实验室设备预约与管理系统"),
            ("学生姓名", "张 浩"),
            ("学　　号", "250223101156"),
            ("班　　级", "25 级计算机科学与技术 1 班"),
            ("指导教师", "陈 艺"),
            ("完成日期", "2026 年 12 月"),
        ],
        "本文档对应课程设计任务链第 1 环节“架构设计”，说明系统的分层架构、模块划分、面向对象模型、"
        "关键流程、通信协议与并发设计，为后续数据库实现、核心代码编写、测试与最终报告提供设计依据。",
    )

    b.h1("1 项目概述与设计目标")
    b.h2("1.1 项目背景")
    b.para("高校实验室设备种类多、使用时段集中，传统人工登记存在冲突难查、逾期难追、信用无记录等问题。"
           "本项目设计并实现一套面向校内实验室的设备预约与管理系统：学生与教师通过命令行客户端登录后查询设备、"
           "按 30 分钟粒度预约、签到与归还；管理员维护设备与维护时段、查看全部预约并管理用户信用分；"
           "服务端通过 TCP Socket 提供远程访问，并使用 MySQL 持久化业务数据。")
    b.para("系统采用客户端/服务端（C/S）结构，核心业务集中在服务端完成，客户端只负责菜单交互与协议收发，"
           "既满足课程设计对网络通信与多线程的要求，也保证业务规则不被客户端绕过。")
    b.h2("1.2 功能范围")
    b.para("系统共实现 8 项业务功能（F01–F08），每项功能均对应明确的输入、处理与输出，具体如表 1-1 所示。")
    t = REPORT_TABLES[0]
    b.table(t[0], t[1:], widths=[1.6, 2.8, 11.6], caption="表 1-1 系统功能需求与业务规则",
            aligns=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT])
    b.h2("1.3 非功能需求")
    b.bullet("**一致性**：同一设备同一时段只能有一个有效预约；并发提交时不能超约、不能重复扣分。")
    b.bullet("**安全性**：口令使用 PBKDF2 加盐哈希存储；所有 SQL 使用参数化查询；接口按角色鉴权；不记录明文口令。")
    b.bullet("**可靠性**：异常统一转换为错误码返回，服务端线程池与定时任务异常隔离，单个请求失败不影响其他连接。")
    b.bullet("**可维护性**：控制层、业务层、数据访问层分离；规则与处罚以接口封装；实体状态只能经受控方法迁移。")
    b.bullet("**可测试性**：业务时间通过 `Clock` 注入，测试可使用固定时钟；DAO 与服务均支持连接真实测试库验证。")
    b.bullet("**易用性**：命令行客户端按角色展示菜单，持续提示当前操作与输入格式；主菜单可重新显示，任意子功能可取消。")
    b.h2("1.4 架构设计原则")
    b.bullet("**分层与单向依赖**：上层依赖下层接口，下层不感知上层；包依赖方向固定为 client / server → service → dao → domain。")
    b.bullet("**面向接口编程**：预约规则、处罚规则、通知方式与持久化操作均定义为接口，业务层不依赖具体实现类。")
    b.bullet("**领域模型承载业务规则**：`Reservation` 的签到、取消、归还、逾期等状态迁移由实体自身校验并抛业务异常。")
    b.bullet("**事务边界在业务层**：DAO 只执行单条 SQL，跨表业务在 `TransactionManager` 的一个事务中完成。")
    b.bullet("**并发防护分层**：JVM 设备锁降低竞争，数据库行锁保证跨连接一致，条件 UPDATE 保证状态迁移幂等。")
    b.bullet("**配置外置**：端口、线程池大小、数据库连接、签到宽限期等放在属性文件，并允许环境变量覆盖。")

    b.h1("2 系统总体架构")
    b.h2("2.1 分层架构")
    b.para("系统分为客户端、服务端控制层、业务层、数据访问层与数据库五部分，如图 2-1 所示。客户端通过"
           "行分隔 JSON 协议与服务端通信；服务端控制层解析请求并分发，业务层完成规则校验与事务编排，"
           "数据访问层通过 JDBC 操作 MySQL。")
    b.figure(DIAGRAMS / "arch.png", "图 2-1 系统总体架构图", max_width=15.2)
    b.para("客户端的 `ConsoleClient` 只承担输入输出与参数收集；`ServerConnection` 负责一次连接内的请求-响应同步通信。"
           "服务端的 `LabServer` 负责监听端口与线程调度，`ClientHandler` 负责单连接读写，`RequestRouter` 根据 `action` "
           "分发到对应服务；`AppContext` 负责装配策略、服务与数据访问对象，降低类之间耦合。")
    b.h2("2.2 功能模块划分")
    t = REPORT_TABLES[1]
    b.table(t[0], t[1:], widths=[2.3, 3.1, 5.4, 5.2], caption="表 2-1 功能模块划分与职责",
            aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 4)
    b.h2("2.3 技术选型")
    t = REPORT_TABLES[13]
    b.table(t[0], t[1:], widths=[4.2, 11.8], caption="表 2-2 开发与运行环境",
            aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 2)
    b.h2("2.4 部署与运行拓扑")
    b.para("系统运行时由三类进程构成：MySQL 数据库（监听 3306 端口，数据库名 `labres`，测试使用 `labres_test`）、"
           "服务端进程（默认监听 9527 端口，也可通过启动参数或 `LABRES_SERVER_PORT` 修改）以及一个或多个命令行客户端"
           "（通过 `127.0.0.1 9527` 连接服务端）。服务端为无状态请求处理 + 内存会话，重启后需要重新登录；"
           "客户端可以同时运行多个，用于演示并发抢约、管理员管理等场景。")

    b.h1("3 模块与包结构设计")
    b.h2("3.1 包结构与依赖")
    b.para("项目源码统一位于 `edu.cjsy.labres` 包下，按职责划分为 10 个一级包（`service` 与 `dao` 下再分实现子包），"
           "包结构与职责如表 3-1 所示。")
    b.table(
        ["包名", "主要类", "职责说明"],
        [
            ["`domain`", "User/Student/Teacher/Admin、Equipment/FixedEquipment/PortableEquipment、Reservation、Lab、MaintenanceRecord、CreditLog、枚举与工厂",
             "领域实体、继承体系、状态机与派生规则；不依赖 JDBC 与网络"],
            ["`service`", "AuthService、EquipmentService、ReservationService、AdminService、ReservationTaskService 及实现",
             "业务规则编排、事务边界、权限校验、定时任务；以接口暴露能力"],
            ["`service.policy`", "ReservationPolicy、DefaultReservationPolicy、PenaltyPolicy、DefaultPenaltyPolicy、ReservationContext",
             "可替换的预约校验规则与信用处罚策略"],
            ["`service.notify`", "NotificationSender、ConsoleNotificationSender、NoopNotificationSender",
             "预约成功、未签到、逾期等事件的通知扩展点"],
            ["`service.support`", "EquipmentLockManager", "按设备编号维护 JVM 内可重入锁，串行化同设备写操作"],
            ["`dao` / `dao.impl`", "UserDao、LabDao、EquipmentDao、ReservationDao、MaintenanceDao、CreditLogDao 及 Jdbc*Dao、DaoFactory、DBUtil、TransactionManager",
             "数据访问接口、JDBC 实现、连接与事务模板"],
            ["`protocol`", "Request、Response、JsonUtil", "行分隔 JSON 协议对象与 Gson 封装"],
            ["`server`", "LabServer、ClientHandler、RequestRouter、SessionManager、ResponseMapper、ServerMain",
             "TCP 服务端、线程池与定时任务调度、请求路由、会话管理与响应映射"],
            ["`client`", "ClientMain、ConsoleClient、ServerConnection", "命令行客户端界面、交互菜单与 Socket 客户端通信"],
            ["`config` / `util` / `exception`", "AppContext、AppConfig、PasswordUtil、TimeUtil、BusinessException 及子类",
             "依赖装配、配置读取、密码与时间工具、层次化业务异常"],
        ],
        widths=[2.6, 6.6, 6.8],
        caption="表 3-1 包结构与职责划分",
    )
    b.h2("3.2 请求处理链路")
    b.para("一次业务请求沿固定链路执行：`ConsoleClient` 收集输入并组装 `data` → `ServerConnection` 写入一行 JSON → "
           "`ClientHandler` 读取一行并解析 → `RequestRouter` 校验会话并调用对应 `Service` → 服务层通过 `DaoFactory(conn)` "
           "获取 DAO 并执行 SQL → 服务层返回领域对象 → `ResponseMapper` 转为 Map → 最终由 `ClientHandler` 写回响应。"
           "整个链路中只有 `RequestRouter` 接触协议对象，业务层与 DAO 不感知 JSON 与 Socket，便于独立测试与后续更换前端。")

    b.h1("4 面向对象设计")
    b.h2("4.1 领域模型类图")
    b.para("领域模型包含用户、实验室、设备、预约、维护记录、信用流水六类核心对象，以及两个继承体系和一个状态机实体，"
           "如图 4-1 所示。")
    b.figure(DIAGRAMS / "class_domain.png", "图 4-1 领域模型类图", max_width=15.2)
    b.h2("4.2 继承与多态设计")
    t = REPORT_TABLES[11]
    b.table(t[0], t[1:], widths=[3.0, 5.2, 7.8], caption="表 4-1 继承体系与多态设计",
            aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 3)
    b.para("用户抽象基类 `User` 声明 `role()`、`maxReservationHours()`、`maxActiveReservations()`、`maxAdvanceDays()`、"
           "`minCreditToReserve()` 五个抽象方法，由 `Student`、`Teacher`、`Admin` 分别实现，三者配额如下表 4-2。"
           "预约策略只依赖 `User` 抽象类型调用这些方法，不写 `instanceof` 分支；设备侧同理，`FixedEquipment` 与 "
           "`PortableEquipment` 分别给出可约时长、逾期费率与使用提示。")
    b.table(
        ["角色", "单次最长时长", "同时有效预约上限", "最多提前天数", "最低信用分", "设备类型费率（固定/便携）"],
        [
            ["学生 Student", "4 小时", "2 个", "3 天", "60", "固定 2 分/小时，便携 5 分/小时"],
            ["教师 Teacher", "8 小时", "4 个", "7 天", "60", "同上，单次上限取用户与设备较小值"],
            ["管理员 Admin", "12 小时", "10 个", "30 天", "60", "管理员主要做管理，也可按同一规则预约"],
        ],
        widths=[2.5, 2.3, 2.6, 2.2, 1.9, 4.5],
        caption="表 4-2 三种角色的预约配额（多态实现）",
        aligns=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER,
                WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT],
    )
    b.h2("4.3 接口与实现")
    t = REPORT_TABLES[12]
    b.table(t[0], t[1:], widths=[3.2, 4.2, 3.6, 5.0], caption="表 4-3 主要接口、实现类与调用方",
            aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 4)
    b.h2("4.4 主要类及职责")
    t = REPORT_TABLES[10]
    b.table(t[0], t[1:], widths=[3.3, 3.7, 4.4, 4.6], caption="表 4-4 主要业务类职责",
            font_size=8.3, aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 4)

    b.h1("5 关键流程与协作设计")
    b.h2("5.1 预约业务流程")
    b.para("预约是系统最核心也最复杂的流程，需要依次完成参数校验、设备状态检查、时间规则检查、角色配额检查、"
           "信用门槛检查、维护时段与已有预约冲突检查，并在全部通过后写入数据库。流程如图 5-1 所示。")
    b.figure(DIAGRAMS / "flow_reserve.png", "图 5-2-1 提交预约业务流程图", max_width=15.0)
    b.h2("5.2 预约时序设计")
    b.para("从客户端提交预约到返回预约号的时序如图 5-2 所示：客户端发送 RESERVE 请求，服务端先校验会话，再进入"
           "预约服务；服务层获取设备锁、开启事务、加行锁、执行规则校验并插入预约，最后提交事务并发送通知。")
    b.figure(DIAGRAMS / "sequence.png", "图 5-2-2 提交预约时序图", max_width=15.2)
    b.h2("5.3 服务层结构")
    b.para("业务层由五个服务接口及实现组成，公共依赖（事务管理器、策略、锁管理器、通知器、时钟）通过构造方法注入，"
           "由 `AppContext` 统一装配，类结构如图 5-3 所示。")
    b.figure(DIAGRAMS / "class_service.png", "图 5-2-3 业务层类图", max_width=15.2)
    b.h2("5.4 数据访问层结构")
    b.para("数据访问层采用接口 + JDBC 实现 + 工厂的结构，`DaoFactory` 持有一个数据库连接并按需创建各 DAO，"
           "使多个 DAO 可以共享同一事务连接，结构如图 5-4 所示。")
    b.figure(DIAGRAMS / "class_dao.png", "图 5-2-4 数据访问层类图", max_width=15.2)

    b.h1("6 通信协议与并发架构")
    b.h2("6.1 协议格式")
    b.para("客户端与服务端之间采用 UTF-8 编码的行分隔 JSON 协议：每个请求或响应占一行，以换行符结束。"
           "请求包含 `action`（操作名）、`token`（登录令牌，可为空）与 `data`（业务参数）；响应包含 `success`、"
           "`code`、`message` 与 `data`。")
    b.code(
        '// 请求示例\n'
        '{"action":"RESERVE","token":"<32 位令牌>","data":{"equipmentId":1,"start":"2026-12-23 10:00","end":"2026-12-23 12:00"}}\n'
        '// 成功响应示例\n'
        '{"success":true,"code":"OK","message":"预约成功","data":{"id":4,"status":"RESERVED", ...}}\n'
        '// 失败响应示例\n'
        '{"success":false,"code":"CONFLICT","message":"该时段已被预约，请选择其他时段","data":null}',
        caption="代码 6-1 协议请求与响应示例",
    )
    b.para("主要 `action` 包括：`PING`、`LOGIN`、`LOGOUT`、`LIST_LABS`、`LIST_EQUIPMENT`、`LIST_SLOTS`、`RESERVE`、"
           "`CANCEL`、`CHECK_IN`、`RETURN`、`MY_RESERVATIONS`、`ALL_RESERVATIONS`、`ADMIN_ADD_EQUIPMENT`、"
           "`ADMIN_UPDATE_EQUIPMENT`、`ADMIN_SET_EQUIPMENT_STATUS`、`ADMIN_ADD_MAINTENANCE`、`ADMIN_LIST_MAINTENANCE`、"
           "`ADMIN_LIST_USERS`、`ADMIN_ADJUST_CREDIT`、`ADMIN_CREDIT_LOGS`。错误码包括 `VALIDATION_ERROR`、"
           "`CONFLICT`、`NOT_FOUND`、`AUTH_FAILED`、`FORBIDDEN`、`BAD_REQUEST` 与 `INTERNAL_ERROR`，"
           "由 `RequestRouter` 统一将 `BusinessException` 转换为对应响应。")
    b.h2("6.2 线程模型")
    b.para("服务端采用“一接受线程 + 固定大小工作线程池 + 单线程定时任务”的模型：`LabServer` 的主线程循环执行 "
           "`ServerSocket.accept()`，每接受一个连接就提交一个 `ClientHandler` 给 `Executors.newFixedThreadPool(poolSize)`；"
           "定时任务由 `ScheduledExecutorService` 以固定延迟周期运行。会话保存在 `ConcurrentHashMap<String, Session>` 中，"
           "支持多客户端并发登录与访问；线程池大小与定时任务周期来自 `app.properties`，可按机器情况调整。")
    b.h2("6.3 并发与事务设计")
    b.para("预约、归还、维护登记等写操作同时可能被多个客户端触发。系统采用三层防护保证一致性，如表 6-1 所示。")
    b.table(
        ["层次", "实现手段", "解决的问题"],
        [
            ["JVM 内设备锁", "`EquipmentLockManager` 使用 `ConcurrentHashMap<Long, ReentrantLock>` 按设备编号加锁，锁在 try/finally 中释放",
             "同一设备同一时刻只有一个预约/维护事务进入，减少数据库行锁竞争，并保证单机内的执行顺序"],
            ["数据库行锁与事务", "`TransactionManager` 手动提交/回滚；`reserve` 先 `lockById` 锁用户行、再锁设备行，`return`/定时任务使用 `findByIdForUpdate` 锁定预约行",
             "跨连接、跨进程仍能保证“检查—写入”原子性；固定加锁顺序避免死锁；D02 修复后并发预约不再突破用户有效预约上限"],
            ["条件更新（CAS）与幂等", "预约状态迁移使用 `UPDATE ... WHERE status = 旧状态` 并检查影响行数；`finish` 使用 `WHERE status IN ('IN_USE','OVERDUE')`；定时任务二次确认状态",
             "重复签到、重复归还、重复执行定时任务不会重复改状态或重复扣分；并发归还只有一个线程成功"],
        ],
        widths=[2.4, 7.4, 6.2],
        caption="表 6-1 并发与事务的三层防护",
    )
    b.para("此外，信用分变更采用“先锁定用户行再计算实际增减”，使同一用户多笔预约同时归还时不会丢失更新；"
           "归还时实际扣分与信用流水在同一事务内写入，保证账实一致。")
    b.h2("6.4 定时任务设计")
    b.para("定时任务由 `ReservationTaskServiceImpl.processDueTasks()` 实现，每次执行分两步：先查询超过签到宽限期仍为 "
           "`RESERVED` 的预约，标记为 `NO_SHOW` 并按策略扣 10 分写信用流水；再查询超过结束时间仍为 `IN_USE` 的预约，"
           "标记为 `OVERDUE` 并通知用户尽快归还。每笔处理在独立事务中通过条件更新完成，重复执行不会重复扣分。")

    b.h1("7 架构评估与演进")
    b.h2("7.1 设计优势")
    b.bullet("**职责清晰**：业务规则集中在领域实体与策略类中，SQL 集中在 DAO 实现中，协议与界面互不渗透。")
    b.bullet("**可替换性强**：预约规则、处罚规则、通知方式均为接口；命令行客户端可替换为 Swing/Web 前端而无需修改服务端。")
    b.bullet("**并发安全**：设备锁、行锁与条件更新组合覆盖了预约、归还、定时任务三类并发场景，并有 4 个并发集成测试验证。")
    b.bullet("**可测试性**：通过 `Clock` 注入固定时间，集成测试可精准覆盖签到宽限、提前天数与逾期边界；`labres_test` 与演示库分离。")
    b.bullet("**安全性**：PBKDF2 加盐哈希、参数化 SQL、会话令牌与角色校验贯穿整个请求链路。")
    b.h2("7.2 约束与已知限制")
    b.bullet("系统面向单机服务端部署，设备锁只在单个 JVM 内生效；多实例部署时需改为数据库行锁或分布式锁作为最终保障。")
    b.bullet("预约限定在同一天内、30 分钟粒度，暂不支持跨天、周期预约与候补队列。")
    b.bullet("会话保存在内存中，服务端重启后会话失效；未实现令牌过期与刷新机制。")
    b.bullet("每次事务新建 JDBC 连接，尚未引入连接池；客户端为命令行界面，不含图形界面。")
    b.h2("7.3 后续演进方向")
    b.para("在不改变业务层与协议的前提下，可以按以下方向演进：接入 HikariCP 连接池提升并发性能；将会话迁移到 Redis 或改为 JWT；"
           "将命令行客户端替换为 Swing 或 Web 前端；增加预约开始前提醒、设备使用统计报表；补充 JMeter 压力测试与 JaCoCo 覆盖率统计。")

    b.selfcheck([
        ["分层架构", "体现控制层、业务层、数据访问层与数据库的分层设计", "2.1 图 2-1、2.2 表 2-1、3.1 表 3-1", "满足"],
        ["模块划分", "模块职责清晰，与功能需求 F01–F08 对应", "1.2 表 1-1、2.2 表 2-1", "满足"],
        ["面向对象", "具有继承、多态、接口、封装且说明设计理由", "4.1–4.4 图 4-1、表 4-1 至表 4-4", "满足"],
        ["数据库概念模型", "给出 E-R 图与主要实体关系说明", "2.1 架构图、数据库阶段文档 E-R 图", "满足"],
        ["关键流程", "预约流程、时序与并发设计清晰可追溯", "5.1–5.4、6.2–6.4", "满足"],
        ["网络与多线程", "体现 Socket 服务端、线程池、定时任务与锁机制", "6.1–6.4", "满足"],
        ["文档一致性", "图、表、类名与实际源码一致", "各图表均取自项目源码与设计材料", "满足"],
    ])
    b.save(OUT_DIR / "01_架构设计说明书.docx", "实验室设备预约与管理系统 架构设计说明书", "Java程序设计综合课程设计 阶段一")


# ================================================================ 阶段 2：数据库实现
def build_doc2():
    b = Builder("Java 程序设计综合课程设计 · 阶段二 数据库实现说明书")
    b.cover(
        "第 2 阶段交付文档",
        "数据库实现说明书",
        "—— 实验室设备预约与管理系统",
        [
            ("项目名称", "实验室设备预约与管理系统"),
            ("学生姓名", "张 浩"),
            ("学　　号", "250223101156"),
            ("班　　级", "25 级计算机科学与技术 1 班"),
            ("指导教师", "陈　艺"),
            ("完成日期", "2026 年 12 月"),
        ],
        "本文档对应课程设计任务链第 2 环节“数据库实现”，说明数据库概念模型、逻辑表结构、约束与索引、"
        "初始化脚本以及 JDBC 数据访问与事务实现，并给出真实执行验证结果。",
    )

    b.h1("1 数据库概述")
    b.h2("1.1 运行环境")
    b.para("数据库采用 MySQL 8.0+（本地以 Docker 容器 `java-JDBC` 运行，映射 3306 端口），存储引擎为 InnoDB，"
           "字符集为 `utf8mb4`，排序规则 `utf8mb4_unicode_ci`。系统使用两个数据库：`labres` 存放演示与运行数据，"
           "`labres_test` 专供 JUnit 集成测试使用，每次测试开始时由测试辅助类重新建表，避免污染演示库。")
    b.h2("1.2 设计目标")
    b.bullet("**第三范式**：消除冗余与传递依赖；同一事实只在一处存储。")
    b.bullet("**完整性**：主键、唯一键、外键与 CHECK 约束在数据库层兜底，防止非法数据写入。")
    b.bullet("**事务一致性**：预约、归还与信用流水等跨表操作在单个事务中完成，异常自动回滚。")
    b.bullet("**并发安全**：通过 `SELECT ... FOR UPDATE` 行锁与条件 UPDATE 支持并发预约、并发归还与定时任务幂等。")
    b.bullet("**可测试、可维护**：表结构与样例数据分别放在 `schema.sql` 与 `sample_data.sql`，由 `init.sql` 统一初始化。")

    b.h1("2 概念结构设计")
    b.h2("2.1 E-R 图")
    b.para("系统包含用户、实验室、设备、预约、维护记录、信用流水六个实体。用户与预约、用户与信用流水、"
           "设备与预约、设备与维护记录、实验室与设备均为一对多联系；预约与信用流水之间为零或一对多联系"
           "（管理员手动调整信用分时 `reservation_id` 为空）。E-R 图如图 2-1 所示。")
    b.figure(DIAGRAMS / "er.png", "图 2-1 数据库 E-R 图", max_width=15.2)
    b.h2("2.2 实体与联系说明")
    b.table(
        ["实体/联系", "主键/参与实体", "联系与基数", "业务说明"],
        [
            ["用户 sys_user", "user_id", "1 : N 预约；1 : N 信用流水；1 : N 维护登记（管理员）",
             "学生、教师、管理员共用一张表，角色差异由 Java 继承体系实现"],
            ["实验室 lab", "lab_id", "1 : N 设备", "包含楼栋、房间号与开放时段；楼栋 + 房间号唯一"],
            ["设备 equipment", "equipment_id", "N : 1 实验室；1 : N 预约；1 : N 维护记录",
             "设备类型 FIXED/PORTABLE、状态 AVAILABLE/RETIRED；资产编号唯一"],
            ["预约 reservation", "reservation_id", "N : 1 用户；N : 1 设备；1 : N 信用流水（可空）",
             "记录预约时段、状态、签到与归还时间；同一设备有效预约时段不允许重叠"],
            ["维护记录 maintenance_record", "maintenance_id", "N : 1 设备；N : 1 管理员",
             "记录设备维护时段与原因；维护期间设备不可预约"],
            ["信用流水 credit_log", "log_id", "N : 1 用户；N : 0..1 预约",
             "记录每次信用分变动值、变动后余额与原因，用于对账与审计"],
        ],
        widths=[3.2, 2.6, 5.0, 5.2],
        caption="表 2-1 实体与联系说明",
    )

    b.h1("3 逻辑结构设计")
    b.h2("3.1 关系模式")
    b.para("将 E-R 图转换为如下六个关系模式（下划线字段为主键，斜体说明外键）：")
    b.bullet("`sys_user(user_id, username, password_hash, real_name, department, role, credit_score, created_at)`")
    b.bullet("`lab(lab_id, name, building, room_no, open_time, close_time)`")
    b.bullet("`equipment(equipment_id, asset_code, name, category, equipment_type, lab_id→lab, status, created_at)`")
    b.bullet("`reservation(reservation_id, user_id→sys_user, equipment_id→equipment, start_time, end_time, status, checked_in_at, returned_at, created_at)`")
    b.bullet("`maintenance_record(maintenance_id, equipment_id→equipment, admin_id→sys_user, start_time, end_time, reason, created_at)`")
    b.bullet("`credit_log(log_id, user_id→sys_user, reservation_id→reservation, delta, balance_after, reason, created_at)`")

    b.h2("3.2 表结构详细设计")
    field_names = ["用户表 sys_user", "实验室表 lab", "设备表 equipment", "预约表 reservation",
                   "维护记录表 maintenance_record", "信用流水表 credit_log"]
    field_desc = [
        "存储登录账号与角色、信用分等公共属性；口令只保存 PBKDF2 哈希，不保存明文。",
        "存储实验室名称、位置与开放时间；`chk_lab_hours` 保证开放开始时间早于结束时间。",
        "存储设备基础信息；`equipment_type` 与 `status` 使用 ENUM 约束；`asset_code` 唯一；外键关联实验室。",
        "预约核心表；`status` 枚举 6 种状态；`chk_reservation_time` 保证结束晚于开始；按设备与时段建立联合索引。",
        "记录管理员登记的维护时段与原因；外键关联设备与管理员。",
        "记录信用分每一次变动；`balance_after` 受 CHECK 约束在 0–100；`reservation_id` 可空以支持管理员手动调整。",
    ]
    # 报告中表索引 3..8 依次为六张表字段
    for i, (name, desc, idx) in enumerate(zip(field_names, field_desc, [3, 4, 5, 6, 7, 8])):
        b.h3(f"（{i + 1}）{name}")
        b.para(desc)
        t = REPORT_TABLES[idx]
        b.table(t[0], t[1:], widths=[3.2, 3.2, 1.8, 4.5, 3.3], caption=f"表 3-{i + 1} {name}字段设计",
                font_size=8.5,
                aligns=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER,
                        WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT])

    b.h2("3.3 约束与索引设计")
    b.table(
        ["表名", "主键", "唯一约束", "外键", "CHECK 约束", "业务索引"],
        [
            ["sys_user", "user_id", "uk_user_username(username)", "无", "chk_user_credit(credit_score 0–100)", "无"],
            ["lab", "lab_id", "uk_lab_room(building, room_no)", "无", "chk_lab_hours(open_time < close_time)", "无"],
            ["equipment", "equipment_id", "uk_equipment_asset(asset_code)", "fk_equipment_lab(lab_id→lab)",
             "无", "idx_equipment_lab(lab_id)"],
            ["reservation", "reservation_id", "无",
             "fk_reservation_user(user_id→sys_user)；fk_reservation_equipment(equipment_id→equipment)",
             "chk_reservation_time(end_time > start_time)",
             "idx_reservation_equipment_time(equipment_id, start_time, end_time)；idx_reservation_user(user_id)；idx_reservation_status(status)"],
            ["maintenance_record", "maintenance_id", "无",
             "fk_maintenance_equipment；fk_maintenance_admin", "chk_maintenance_time(end_time > start_time)",
             "idx_maintenance_equipment(equipment_id, start_time, end_time)"],
            ["credit_log", "log_id", "无", "fk_credit_user(user_id→sys_user)；fk_credit_reservation(reservation_id→reservation)",
             "chk_credit_balance(balance_after 0–100)", "idx_credit_user(user_id)"],
        ],
        widths=[2.6, 2.0, 3.0, 3.9, 2.7, 3.8],
        caption="表 3-7 主键、外键、唯一约束与索引汇总",
        font_size=8.0,
    )
    b.h2("3.4 范式分析")
    b.para("六张表的非主属性均完全函数依赖于主键，不存在部分依赖与传递依赖：用户角色与信用分只存于 `sys_user`，"
           "实验室位置只存于 `lab`，设备所属实验室通过 `lab_id` 引用，预约只保存用户编号与设备编号而不冗余用户名、"
           "设备名，维护记录与信用流水同理。用户显示名称、设备名称与资产编号由 DAO 联表查询生成，不落库冗余，"
           "因此满足第三范式；同时，按外键与常用查询条件建立索引，兼顾查询效率。")

    b.h1("4 数据库实现脚本")
    b.h2("4.1 脚本组织与执行顺序")
    b.table(
        ["脚本文件", "作用", "关键内容"],
        [
            ["`sql/schema.sql`", "重建表结构", "按依赖顺序 DROP 六张表，再 CREATE 表、主键、唯一键、CHECK、外键与索引"],
            ["`sql/sample_data.sql`", "导入样例数据", "6 个用户（口令均为 PBKDF2 哈希）、3 个实验室、8 台设备、3 条预约、1 条维护记录、1 条信用流水"],
            ["`sql/init.sql`", "一键初始化", "创建 labres 与 labres_test 数据库、应用账号 labres/labres123，依次导入 schema.sql 与 sample_data.sql"],
            ["`scripts/init-db.sh`", "命令封装", "读取环境变量中的主机、端口与 root 口令，调用 mysql 客户端执行 init.sql"],
        ],
        widths=[3.4, 3.2, 9.4],
        caption="表 4-1 数据库脚本清单",
    )
    b.h2("4.2 关键 DDL 摘录")
    b.code(
        '''CREATE TABLE sys_user (
    user_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户编号',
    username      VARCHAR(32)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(255) NOT NULL COMMENT 'PBKDF2 加盐哈希',
    real_name     VARCHAR(32)  NOT NULL COMMENT '真实姓名',
    department    VARCHAR(64)  NULL COMMENT '院系/部门',
    role          ENUM('STUDENT','TEACHER','ADMIN') NOT NULL COMMENT '角色',
    credit_score  INT          NOT NULL DEFAULT 100 COMMENT '信用分（0-100）',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT chk_user_credit CHECK (credit_score BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统用户';

CREATE TABLE reservation (
    reservation_id BIGINT   NOT NULL AUTO_INCREMENT COMMENT '预约编号',
    user_id        BIGINT   NOT NULL COMMENT '预约人',
    equipment_id   BIGINT   NOT NULL COMMENT '设备',
    start_time     DATETIME NOT NULL COMMENT '开始时间',
    end_time       DATETIME NOT NULL COMMENT '结束时间',
    status         ENUM('RESERVED','IN_USE','OVERDUE','COMPLETED','CANCELLED','NO_SHOW')
                   NOT NULL DEFAULT 'RESERVED' COMMENT '状态',
    checked_in_at  DATETIME NULL COMMENT '签到时间',
    returned_at    DATETIME NULL COMMENT '归还时间',
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (reservation_id),
    KEY idx_reservation_equipment_time (equipment_id, start_time, end_time),
    KEY idx_reservation_user (user_id),
    KEY idx_reservation_status (status),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES sys_user (user_id),
    CONSTRAINT fk_reservation_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT chk_reservation_time CHECK (end_time > start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '设备预约';''',
        caption="代码 4-1 用户表与预约表建表语句（节选）",
        size=7.6,
    )
    b.h2("4.3 样例数据说明")
    b.para("`sample_data.sql` 中所有账号、姓名、设备与预约均为虚构数据：包含管理员 `admin`、2 名教师、3 名学生，"
           "其中 `student03` 信用分为 55，用于演示信用门槛拦截；8 台设备覆盖固定设备与便携设备、可用与已停用状态；"
           "3 条预约包含已预约与已完成状态，1 条维护记录与 1 条信用流水用于演示冲突校验与流水查询。")

    b.h1("5 JDBC 数据访问与事务实现")
    b.h2("5.1 DAO 接口与实现结构")
    b.para("六个 DAO 接口分别对应六张表，实现类位于 `dao.impl` 包并以 `Jdbc` 为前缀；`DaoFactory` 持有 `Connection` "
           "并按需创建 DAO，`TransactionManager` 负责连接获取、提交与回滚。主要数据操作如表 5-1 所示。")
    t = REPORT_TABLES[9]
    b.table(t[0], t[1:], widths=[1.8, 2.4, 4.8, 7.0], caption="表 5-1 DAO 操作与关键 SQL 说明",
            font_size=8.2, aligns=[WD_ALIGN_PARAGRAPH.LEFT] * 4)
    b.h2("5.2 连接与事务模板")
    b.code(
        '''public <T> T execute(SqlFunction<T> action) {
    try (Connection connection = DBUtil.getConnection()) {
        connection.setAutoCommit(false);
        try {
            T result = action.apply(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            rollbackQuietly(connection, e);
            throw e;
        }
    } catch (SQLException e) {
        throw new DataAccessException("数据库访问失败：" + e.getMessage(), e);
    }
}''',
        caption="代码 5-1 TransactionManager 事务模板",
    )
    b.para("事务模板通过函数式接口 `SqlFunction<T>` 接收一组 DAO 操作，在同一个连接上执行：正常结束提交，"
           "抛出 `SQLException` 或运行时异常时回滚并保留原始异常，回滚失败以 suppressed 方式附加；"
           "连接通过 try-with-resources 自动关闭，避免资源泄漏。")
    b.h2("5.3 并发控制 SQL")
    b.code(
        '''-- 预约时按设备查询会阻塞时段的状态（RESERVED / IN_USE / OVERDUE）
SELECT ... FROM reservation
 WHERE equipment_id = ? AND status IN ('RESERVED','IN_USE','OVERDUE')
   AND start_time < ? AND end_time > ?;

-- 行锁：归还、签到、定时任务先锁定预约行
SELECT ... FROM reservation WHERE reservation_id = ? FOR UPDATE;

-- 行锁：预约与维护登记先锁定设备行，预约时同时锁定用户行
SELECT ... FROM equipment WHERE equipment_id = ? FOR UPDATE;
SELECT ... FROM sys_user WHERE user_id = ? FOR UPDATE;

-- 条件更新（CAS）：重复签到 / 重复归还只会有一次成功
UPDATE reservation SET status = 'IN_USE', checked_in_at = ?
 WHERE reservation_id = ? AND status = 'RESERVED';
UPDATE reservation SET status = 'COMPLETED', returned_at = ?
 WHERE reservation_id = ? AND status IN ('IN_USE', 'OVERDUE');

-- 统计用户当前有效预约数量
SELECT COUNT(*) FROM reservation
 WHERE user_id = ? AND status IN ('RESERVED','IN_USE','OVERDUE');''',
        caption="代码 5-2 预约 DAO 关键 SQL（节选）",
        size=7.8,
    )
    b.h2("5.4 约束异常与回滚验证")
    b.para("DAO 集成测试 `DaoIntegrationTest` 通过真实测试库验证唯一键、外键与 CHECK 约束：重复用户名、非法外键、"
           "结束时间早于开始时间都会触发数据库异常，由 DAO 统一包装为 `DataAccessException`；"
           "当业务代码在事务中抛出运行时异常时，`TransactionManager` 自动回滚，测试验证回滚后无残留记录。")

    b.h1("6 数据库运行验证")
    b.h2("6.1 初始化与表清单")
    b.para("在项目根目录执行 `./scripts/init-db.sh`（其内部调用 `mysql < sql/init.sql`）后，在 `labres` 库中执行 "
           "`SHOW TABLES` 与行数统计，实际输出如下：")
    b.code(
        '''mysql> USE labres;
mysql> SHOW TABLES;
Tables_in_labres
credit_log
equipment
lab
maintenance_record
reservation
sys_user

mysql> SELECT 'sys_user' AS table_name, COUNT(*) AS rows_count FROM sys_user
    -> UNION ALL SELECT 'lab', COUNT(*) FROM lab
    -> UNION ALL SELECT 'equipment', COUNT(*) FROM equipment
    -> UNION ALL SELECT 'reservation', COUNT(*) FROM reservation
    -> UNION ALL SELECT 'maintenance_record', COUNT(*) FROM maintenance_record
    -> UNION ALL SELECT 'credit_log', COUNT(*) FROM credit_log;
+----------------------+------------+
| table_name           | rows_count |
+----------------------+------------+
| sys_user             |          6 |
| lab                  |          3 |
| equipment            |          8 |
| reservation          |          3 |
| maintenance_record   |          1 |
| credit_log           |          1 |
+----------------------+------------+
6 rows in set (0.00 sec)''',
        caption="代码 6-1 数据库初始化后的真实查询结果",
        size=7.8,
    )
    b.h2("6.2 约束与索引验证")
    b.para("查询 `information_schema.table_constraints` 可确认数据库实际创建了 6 个主键、3 个业务唯一约束、7 个外键与 5 个 CHECK 约束；"
           "查询 `information_schema.statistics` 可确认上述复合索引与单列索引均已生效。主要约束如下表所示，"
           "与 3.3 节设计一致。")
    b.table(
        ["约束类型", "数量", "明细"],
        [
            ["PRIMARY KEY", "6", "sys_user(user_id)、lab(lab_id)、equipment(equipment_id)、reservation(reservation_id)、maintenance_record(maintenance_id)、credit_log(log_id)"],
            ["UNIQUE", "3", "uk_user_username(username)、uk_lab_room(building, room_no)、uk_equipment_asset(asset_code)"],
            ["FOREIGN KEY", "7", "fk_equipment_lab、fk_reservation_user、fk_reservation_equipment、fk_maintenance_equipment、fk_maintenance_admin、fk_credit_user、fk_credit_reservation"],
            ["CHECK", "5", "chk_user_credit、chk_lab_hours、chk_reservation_time、chk_maintenance_time、chk_credit_balance"],
        ],
        widths=[2.5, 1.5, 12.0],
        caption="表 6-1 数据库约束统计（来自 information_schema 实际查询）",
    )
    b.h2("6.3 测试库与集成测试验证")
    b.para("集成测试指向独立测试库 `labres_test`（见 `src/test/resources/db.properties`），测试启动时由 `TestDatabase` "
           "执行建表脚本并写入隔离数据。与数据库相关的 29 个集成测试覆盖：DAO 增删改查与联表字段、唯一键/外键/CHECK "
           "约束与事务回滚、有效预约过滤、预约并发（10 线程抢同一时段仅 1 个成功）、并发归还只扣一次分、"
           "同一用户并发预约不超过上限、定时任务幂等、Socket 端到端流程等，全部通过。")

    b.h1("7 安全性与完整性保障")
    b.bullet("**防 SQL 注入**：所有 SQL 均使用 `PreparedStatement` 与 `?` 占位符，DAO 层没有拼接用户输入。")
    b.bullet("**口令保护**：`sys_user.password_hash` 保存 `pbkdf2$120000$盐$密钥` 格式的哈希（120000 次迭代、16 字节随机盐、256 位密钥），"
             "服务端不返回口令哈希。")
    b.bullet("**最小权限**：`sql/init.sql` 创建的 `labres` 账号只授予 `labres` 与 `labres_test` 两个库的权限；"
             "root 账号只用于初始化，应用连接使用 `labres/labres123`（本地演示账号）。")
    b.bullet("**配置脱敏**：数据库地址、账号、口令集中在 `db.properties`，可通过 `LABRES_DB_URL`、`LABRES_DB_USER`、"
             "`LABRES_DB_PASSWORD` 环境变量覆盖；仓库不包含任何真实生产凭据。")
    b.bullet("**数据完整性**：外键、唯一键、CHECK 约束与事务回滚共同保证数据合法；信用流水与用户当前信用分在同一事务内更新。")

    b.h1("8 小结与优化方向")
    b.para("数据库设计遵循第三范式，通过 6 张表、完整约束与 4 类索引支撑了系统的全部功能；JDBC 层以 DAO 接口、"
           "事务模板、行锁与条件更新实现了并发安全的数据访问，并经真实 MySQL 与 59 个测试用例验证。")
    b.para("后续可优化方向：引入 HikariCP 连接池替代每次新建连接；为高频查询补充覆盖索引；增加数据库备份与恢复脚本；"
           "对大表引入分页查询；在更大规模并发下通过压测调整事务隔离级别与索引策略。")

    b.selfcheck([
        ["概念模型", "给出 E-R 图与实体联系说明", "2.1 图 2-1、2.2 表 2-1", "满足"],
        ["逻辑结构", "六张表字段、类型、主键/外键、约束完整", "3.2 表 3-1 至表 3-6", "满足"],
        ["范式与索引", "满足 3NF 并说明索引设计依据", "3.3 表 3-7、3.4", "满足"],
        ["脚本可执行", "建表、样例数据、初始化脚本齐全且可复现", "4.1 表 4-1、4.2 代码 4-1、6.1 实际输出", "满足"],
        ["JDBC 实现", "体现 DAO 接口、事务、行锁与参数化 SQL", "5.1 表 5-1、代码 5-1 与 5-2", "满足"],
        ["运行验证", "有真实查询结果与集成测试验证", "6.1 代码 6-1、6.2 表 6-1、6.3", "满足"],
        ["安全与完整性", "约束、权限、口令哈希与配置外置说明清楚", "7 章、4.1", "满足"],
    ])
    b.save(OUT_DIR / "02_数据库实现说明书.docx", "实验室设备预约与管理系统 数据库实现说明书", "Java程序设计综合课程设计 阶段二")


# ================================================================ 阶段 3：核心代码
def build_doc3():
    b = Builder("Java 程序设计综合课程设计 · 阶段三 核心代码说明书")
    b.cover(
        "第 3 阶段交付文档",
        "核心代码说明书",
        "—— 实验室设备预约与管理系统",
        [
            ("项目名称", "实验室设备预约与管理系统"),
            ("学生姓名", "张 浩"),
            ("学　　号", "250223101156"),
            ("班　　级", "25 级计算机科学与技术 1 班"),
            ("指导教师", "陈　艺"),
            ("完成日期", "2026 年 12 月"),
        ],
        "本文档对应课程设计任务链第 3 环节“核心代码”，按“领域模型—策略—业务服务—数据访问—网络通信—客户端”"
        "顺序给出关键实现与设计说明，所有代码均取自项目实际源码。",
    )

    b.h1("1 工程结构与构建")
    b.h2("1.1 工程规模与目录")
    b.para("项目为标准 Maven 工程，主代码位于 `src/main/java/edu/cjsy/labres`，共 76 个 Java 源文件、约 4895 行；"
           "测试代码位于 `src/test/java/edu/cjsy/labres`，共 15 个源文件（12 个测试类、3 个测试辅助类）、约 2152 行；"
           "资源文件包括 `app.properties`、`db.properties` 与 `db.properties`（测试）；数据库脚本位于 `sql/`。"
           "入口类为服务端 `edu.cjsy.labres.server.ServerMain` 与客户端 `edu.cjsy.labres.client.ClientMain`。")
    b.h2("1.2 构建与运行")
    b.code(
        '''# 编译与测试（使用项目自带 Maven 包装脚本，固定 JDK 27 并调用本机 Maven 3.9.9）
./mvnw clean test          # 全量 59 个用例：30 个单元测试 + 29 个集成测试
./mvnw clean package       # 生成可执行 JAR：target/lab-reservation.jar
./scripts/init-db.sh       # 初始化 MySQL 中的 labres / labres_test 与样例数据

# 终端 1：启动服务端（默认 9527 端口）
./scripts/run-server.sh
# 终端 2：启动命令行客户端（默认连接 127.0.0.1:9527）
./scripts/run-client.sh''',
        caption="代码 1-1 构建与启动命令",
        size=8.2,
    )
    b.h2("1.3 核心调用链")
    b.para("系统的一次完整请求经过如下调用链，本章后续各节按该链路逐层展开：")
    b.bullet("`ClientMain` → `ConsoleClient`（菜单与环境）→ `ServerConnection.send(action, token, data)`")
    b.bullet("→ `LabServer` 接收连接 → 线程池执行 `ClientHandler.run()` → `JsonUtil.gson().fromJson`")
    b.bullet("→ `RequestRouter.handle(request)` 校验会话并分发 action")
    b.bullet("→ `AuthService` / `EquipmentService` / `ReservationService` / `AdminService`（`TransactionManager` 事务）")
    b.bullet("→ `DaoFactory(conn).userDao()/equipmentDao()/reservationDao()/...` → `PreparedStatement` → MySQL")
    b.bullet("→ 领域对象 → `ResponseMapper` → `Response` → JSON 行 → 客户端输出")

    b.h1("2 领域模型核心代码")
    b.h2("2.1 用户继承体系与多态配额")
    b.para("`User` 是抽象基类，把三类角色共有的字段（编号、用户名、口令哈希、姓名、院系、信用分）封装起来，"
           "用抽象方法声明角色差异化的配额；`Student`、`Teacher`、`Admin` 分别以常量给出各自规则。"
           "业务代码只通过 `User` 引用调用，不需要判断具体角色类型。")
    b.code(
        '''public abstract class User {
    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String realName;
    private final String department;
    private int creditScore;

    public abstract Role role();
    public abstract int maxReservationHours();
    public abstract int maxActiveReservations();
    public abstract int maxAdvanceDays();
    public abstract int minCreditToReserve();

    /** 按增减值调整信用分并限制在 [0,100]，返回调整后的分数。 */
    public int applyCreditDelta(int delta) {
        this.creditScore = Math.max(0, Math.min(100, creditScore + delta));
        return this.creditScore;
    }
}

public class Student extends User {
    public static final int MAX_HOURS = 4;
    public static final int MAX_ACTIVE = 2;
    public static final int MAX_ADVANCE_DAYS = 3;
    public static final int MIN_CREDIT = 60;
    // 构造方法略
    @Override public Role role() { return Role.STUDENT; }
    @Override public int maxReservationHours() { return MAX_HOURS; }
    @Override public int maxActiveReservations() { return MAX_ACTIVE; }
    @Override public int maxAdvanceDays() { return MAX_ADVANCE_DAYS; }
    @Override public int minCreditToReserve() { return MIN_CREDIT; }
}''',
        caption="代码 2-1 User 抽象类与 Student 子类",
        size=7.8,
    )
    b.h2("2.2 设备继承体系")
    b.para("`Equipment` 抽象类封装设备编号、资产编号、名称、类别、所属实验室与状态，声明 `type()`、"
           "`maxReservationHours()`、`overduePenaltyPerHour()` 与 `usageTip()` 四个抽象方法；"
           "`FixedEquipment` 返回 8 小时与 2 分/小时，`PortableEquipment` 返回 12 小时与 5 分/小时，"
           "并把各自的提示语（实验室使用 / 按时归还）通过多态交给客户端展示。")
    b.code(
        '''public abstract class Equipment {
    private final Long id;
    private final String assetCode;
    private final String name;
    private final String category;
    private final Long labId;
    private EquipmentStatus status;

    public abstract EquipmentType type();
    public abstract int maxReservationHours();
    public abstract int overduePenaltyPerHour();
    public abstract String usageTip();

    public boolean isAvailable() {
        return status == EquipmentStatus.AVAILABLE;
    }
}

public class FixedEquipment extends Equipment {
    public static final int MAX_HOURS = 8;
    public static final int PENALTY_PER_HOUR = 2;
    @Override public EquipmentType type() { return EquipmentType.FIXED; }
    @Override public int maxReservationHours() { return MAX_HOURS; }
    @Override public int overduePenaltyPerHour() { return PENALTY_PER_HOUR; }
    @Override public String usageTip() { return "固定设备仅限实验室内使用，请勿搬离实验室。"; }
}''',
        caption="代码 2-2 Equipment 抽象类与 FixedEquipment 子类（节选）",
        size=7.8,
    )
    b.h2("2.3 Reservation 状态机")
    b.para("`Reservation` 私有化状态字段，所有状态变化只能通过 `checkIn`、`cancel`、`finish`、`markNoShow`、"
           "`markOverdue` 等受控方法完成，方法内部校验前置状态与时间窗口，非法迁移抛出 `ConflictException` 或 "
           "`ValidationException`；状态含义与合法迁移如表 2-1 所示。")
    b.table(
        ["状态", "含义", "允许的后续状态", "触发方式"],
        [
            ["RESERVED", "已预约，等待使用", "IN_USE / CANCELLED / NO_SHOW", "预约成功；签到；取消；定时任务超时未签到"],
            ["IN_USE", "使用中", "COMPLETED / OVERDUE", "签到成功；定时任务发现超过结束时间"],
            ["OVERDUE", "已逾期未归还", "COMPLETED", "定时任务标记；归还时结算扣分"],
            ["COMPLETED", "已完成", "终态", "归还成功"],
            ["CANCELLED", "已取消", "终态", "用户在开始前取消"],
            ["NO_SHOW", "未签到", "终态", "超过签到宽限期由定时任务标记并扣分"],
        ],
        widths=[2.2, 3.4, 3.8, 6.6],
        caption="表 2-1 预约状态与迁移规则",
    )
    b.code(
        '''/** 签到：仅 RESERVED 且处于 [开始, 开始+宽限期] 内允许。 */
public void checkIn(LocalDateTime now, int graceMinutes) {
    if (status != ReservationStatus.RESERVED) {
        throw new ConflictException("当前预约状态为“" + status.label() + "”，不可签到");
    }
    if (now.isBefore(startTime)) {
        throw new ValidationException("未到预约开始时间，不能签到");
    }
    if (now.isAfter(startTime.plusMinutes(graceMinutes))) {
        throw new ValidationException("已超过签到宽限期（开始后 " + graceMinutes + " 分钟）");
    }
    this.status = ReservationStatus.IN_USE;
    this.checkedInAt = now;
}

/** 归还/结束使用：仅 IN_USE 或 OVERDUE 可归还。 */
public void finish(LocalDateTime now) {
    if (status != ReservationStatus.IN_USE && status != ReservationStatus.OVERDUE) {
        throw new ConflictException("当前预约状态为“" + status.label() + "”，不可归还");
    }
    this.status = ReservationStatus.COMPLETED;
    this.returnedAt = now;
}''',
        caption="代码 2-3 Reservation 状态迁移方法（节选）",
        size=7.8,
    )

    b.h1("3 策略与规则代码")
    b.h2("3.1 预约规则策略")
    b.para("`DefaultReservationPolicy.validate(ReservationContext)` 集中实现全部预约校验，按“设备状态 → 时间合法性 → "
           "30 分钟对齐 → 不早于当前 → 同一天 → 实验室开放时段 → 提前天数 → 时长上限 → 信用门槛 → 有效预约数 → "
           "维护冲突 → 已有预约冲突”的顺序执行。时长上限取用户配额与设备上限的较小值，体现了用户与设备两层多态。")
    b.code(
        '''public void validate(ReservationContext ctx) {
    User user = ctx.user();
    Equipment equipment = ctx.equipment();
    LocalDateTime start = ctx.start();
    LocalDateTime end = ctx.end();
    LocalDateTime now = ctx.now();

    if (!equipment.isAvailable()) {
        throw new ConflictException("设备“" + equipment.getName() + "”已停用，无法预约");
    }
    if (start == null || end == null) {
        throw new ValidationException("预约开始时间和结束时间不能为空");
    }
    if (!end.isAfter(start)) {
        throw new ValidationException("结束时间必须晚于开始时间");
    }
    if (!TimeUtil.isHalfHourAligned(start) || !TimeUtil.isHalfHourAligned(end)) {
        throw new ValidationException("预约时间必须以 " + SLOT_MINUTES + " 分钟为单位（整点或半点）");
    }
    if (start.isBefore(now)) {
        throw new ValidationException("不能预约过去的时间");
    }
    if (!start.toLocalDate().equals(end.toLocalDate())) {
        throw new ValidationException("预约必须在同一天内完成（跨天预约暂不支持）");
    }
    LocalDate date = start.toLocalDate();
    if (start.isBefore(ctx.lab().openAt(date)) || end.isAfter(ctx.lab().closeAt(date))) {
        throw new ValidationException("预约时间必须在实验室开放时段 "
                + ctx.lab().getOpenTime() + "–" + ctx.lab().getCloseTime() + " 内");
    }
    if (start.isAfter(now.plusDays(user.maxAdvanceDays()))) {
        throw new ValidationException("最多只能提前 " + user.maxAdvanceDays() + " 天预约");
    }
    long minutes = Duration.between(start, end).toMinutes();
    int maxHours = Math.min(user.maxReservationHours(), equipment.maxReservationHours());
    if (minutes > maxHours * 60L) {
        throw new ValidationException("单次预约时长不能超过 " + maxHours + " 小时");
    }
    if (user.getCreditScore() < user.minCreditToReserve()) {
        throw new ValidationException("信用分 " + user.getCreditScore() + " 低于预约门槛 "
                + user.minCreditToReserve() + "，暂不能预约（当前角色：" + user.role().label() + "）");
    }
    if (ctx.activeReservations() >= user.maxActiveReservations()) {
        throw new ConflictException("有效预约数已达上限（" + user.maxActiveReservations() + " 个），请先取消或归还");
    }
    for (MaintenanceRecord record : ctx.maintenances()) {
        if (record.overlaps(start, end)) {
            throw new ConflictException("该时段设备处于维护期（" + record.getReason() + "），无法预约");
        }
    }
    for (Reservation existing : ctx.existingReservations()) {
        if (existing.isBlocking() && existing.overlaps(start, end)) {
            throw new ConflictException("该时段已被预约，请选择其他时段");
        }
    }
}''',
        caption="代码 3-1 DefaultReservationPolicy 预约规则校验",
        size=7.4,
    )
    b.h2("3.2 信用处罚策略")
    b.para("`DefaultPenaltyPolicy` 实现未签到固定扣 10 分；逾期按小时向上取整，按设备类型费率扣分，单次封顶 20 分。"
           "策略通过接口注入服务层，单元测试可直接验证边界值而无需数据库。")
    b.code(
        '''public class DefaultPenaltyPolicy implements PenaltyPolicy {
    public static final int NO_SHOW_PENALTY = -10;
    public static final int MAX_OVERDUE_PENALTY = -20;

    @Override
    public int noShowPenalty() {
        return NO_SHOW_PENALTY;
    }

    @Override
    public int overduePenalty(Equipment equipment, long overdueMinutes) {
        if (overdueMinutes <= 0) {
            return 0;
        }
        long hours = (overdueMinutes + 59) / 60;
        int penalty = (int) Math.min((long) equipment.overduePenaltyPerHour() * hours, (long) -MAX_OVERDUE_PENALTY);
        return -penalty;
    }
}''',
        caption="代码 3-2 DefaultPenaltyPolicy 信用处罚实现",
        size=7.8,
    )
    b.h2("3.3 设备锁管理器与通知接口")
    b.para("`EquipmentLockManager` 使用 `ConcurrentHashMap` 按设备编号创建或复用 `ReentrantLock`，为同一设备的"
           "预约与维护操作提供 JVM 级串行化；`NotificationSender` 定义通知能力，提供控制台与空实现两种实现，"
           "便于生产与测试切换。")
    b.code(
        '''public class EquipmentLockManager {
    private final ConcurrentHashMap<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public ReentrantLock lockFor(long equipmentId) {
        return locks.computeIfAbsent(equipmentId, key -> new ReentrantLock());
    }
}''',
        caption="代码 3-3 EquipmentLockManager 设备级锁管理器",
        size=8.0,
    )

    b.h1("4 业务服务核心代码")
    b.h2("4.1 登录认证")
    b.para("`AuthServiceImpl.login` 在事务模板中按用户名查询用户，使用 `PasswordUtil.verify` 校验 PBKDF2 哈希；"
           "用户不存在与口令错误统一抛出“用户名或密码错误”，避免枚举账号。成功登录后由 `SessionManager` 生成 32 位令牌。")
    b.code(REPORT_TABLES[14][0][0], caption="代码 4-1 AuthServiceImpl 登录认证", size=7.6)
    b.h2("4.2 预约提交与并发控制")
    b.para("`ReservationServiceImpl.reserve` 是并发控制的核心：先获取 JVM 设备锁，再进入事务；事务内按固定顺序先锁用户行"
           "（防止并发突破有效预约上限）、再锁设备行，读取已有预约、维护时段与有效预约数后执行规则校验并插入。"
           "锁的 finally 释放保证异常情况下不会死锁。")
    b.code(REPORT_TABLES[15][0][0], caption="代码 4-2 ReservationServiceImpl.reserve 预约提交", size=7.4)
    b.h2("4.3 归还与逾期扣分")
    b.para("归还流程先用 `findByIdForUpdate` 锁定预约行并校验归属，再锁定用户行，计算逾期分钟与扣分；"
           "调用 `finish` 时将领域对象状态迁移与数据库条件更新结合，若更新影响行数不为 1 则说明状态已被其他线程改变，"
           "抛出冲突并回滚，避免重复扣分；实际扣分与信用流水在同一事务内写入。")
    b.code(REPORT_TABLES[16][0][0], caption="代码 4-3 归还设备与逾期结算（节选）", size=7.4)
    b.h2("4.4 维护时段登记")
    b.para("管理员登记维护时锁定设备行，依次检查维护时段重叠与有效预约冲突，均通过后插入维护记录，"
           "保证维护期不能被预约、已有预约时段也不能被登记为维护。")
    b.code(REPORT_TABLES[17][0][0], caption="代码 4-4 登记维护时段（节选）", size=7.4)
    b.h2("4.5 定时任务处理")
    b.para("`ReservationTaskServiceImpl` 每轮先收集候选预约编号，再逐笔在独立事务中处理：对每笔预约重新读取并校验状态，"
           "通过条件更新修改状态，若用户存在且扣分不为 0 则更新信用分并写流水；单笔失败被捕获记录日志，不影响其他预约。"
           "该方法在 30 秒周期下运行，测试使用固定时钟直接调用验证幂等。")
    b.code(
        '''public TaskSummary processDueTasks() {
    LocalDateTime now = LocalDateTime.now(clock);
    int noShow = processNoShows(now);
    int overdue = markOverdue(now);
    return new TaskSummary(noShow, overdue);
}''',
        caption="代码 4-5 ReservationTaskServiceImpl.processDueTasks 入口",
        size=7.8,
    )

    b.h1("5 数据访问层核心代码")
    b.h2("5.1 事务模板")
    b.para("`TransactionManager.execute` 通过函数式接口接收一组 DAO 操作，在同一个连接上手动提交事务；"
           "DAO 方法只声明 `throws SQLException`，由事务模板统一包装为 `DataAccessException`。")
    b.code(
        '''public <T> T execute(SqlFunction<T> action) {
    try (Connection connection = DBUtil.getConnection()) {
        connection.setAutoCommit(false);
        try {
            T result = action.apply(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            rollbackQuietly(connection, e);
            throw e;
        }
    } catch (SQLException e) {
        throw new DataAccessException("数据库访问失败：" + e.getMessage(), e);
    }
}''',
        caption="代码 5-1 TransactionManager 事务模板",
        size=7.8,
    )
    b.h2("5.2 预约 DAO 关键 SQL")
    b.para("`JdbcReservationDao` 全部使用 `PreparedStatement`。冲突查询只返回会阻塞时段的状态；"
           "签到、归还、状态更新均使用带旧状态条件的 UPDATE，并通过返回值判断是否命中；"
           "定时任务使用专用候选查询减少扫描量。")
    b.code(
        '''private static final String JOIN_SELECT = "SELECT r.reservation_id, r.user_id, r.equipment_id, "
        + "r.start_time, r.end_time, r.status, r.checked_in_at, r.returned_at, r.created_at, "
        + "u.real_name AS user_name, e.name AS equipment_name, e.asset_code "
        + "FROM reservation r JOIN sys_user u ON r.user_id = u.user_id "
        + "JOIN equipment e ON r.equipment_id = e.equipment_id";

public Optional<Reservation> findByIdForUpdate(long id) throws SQLException {
    String sql = "SELECT " + RAW_COLUMNS + " FROM reservation WHERE reservation_id = ? FOR UPDATE";
    // 使用 PreparedStatement 查询并映射为 Reservation
}

public int checkIn(long id, LocalDateTime now) throws SQLException {
    String sql = "UPDATE reservation SET status = 'IN_USE', checked_in_at = ? "
            + "WHERE reservation_id = ? AND status = 'RESERVED'";
    // 返回受影响行数：1 成功，0 表示状态已变化
}

public int finish(long id, LocalDateTime now) throws SQLException {
    String sql = "UPDATE reservation SET status = 'COMPLETED', returned_at = ? "
            + "WHERE reservation_id = ? AND status IN ('IN_USE', 'OVERDUE')";
    // 返回受影响行数
}''',
        caption="代码 5-2 JdbcReservationDao 关键 SQL 与条件更新",
        size=7.4,
    )

    b.h1("6 网络通信核心代码")
    b.h2("6.1 TCP 服务端与线程池")
    b.para("`LabServer.start()` 创建 `ServerSocket`、固定大小线程池与单线程定时任务：主线程接受连接并提交 `ClientHandler`，"
           "定时任务按配置周期处理未签到与逾期，所有线程均为守护线程并带名称前缀便于日志排查。")
    b.code(
        '''serverSocket = new ServerSocket(requestedPort);
boundPort = serverSocket.getLocalPort();
running.set(true);

workerPool = Executors.newFixedThreadPool(poolSize, workerFactory);
scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
    Thread thread = new Thread(runnable, "reservation-task-scheduler");
    thread.setDaemon(true);
    return thread;
});
long interval = Math.max(1, config.taskIntervalSeconds());
scheduler.scheduleWithFixedDelay(this::runScheduledTask, interval, interval, TimeUnit.SECONDS);

acceptThread = new Thread(this::acceptLoop, "lab-server-accept");
acceptThread.setDaemon(true);
acceptThread.start();''',
        caption="代码 6-1 LabServer 线程池与定时任务启动（节选）",
        size=7.6,
    )
    b.h2("6.2 连接处理器与行分隔 JSON 协议")
    b.para("每个连接由线程池中的一个 `ClientHandler` 处理：使用 UTF-8 的 `BufferedReader` 按行读取，跳过空行，"
           "解析为 `Request` 后交给 `RequestRouter`，再把 `Response` 序列化为一行写回并刷新；"
           "非法 JSON 返回 `BAD_REQUEST`，IO 异常只记录日志并关闭当前连接，不影响其他客户端。")
    b.code(
        '''public void run() {
    try (Socket client = socket;
         BufferedReader in = new BufferedReader(
                 new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
         BufferedWriter out = new BufferedWriter(
                 new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            Response response;
            try {
                Request request = JsonUtil.gson().fromJson(line, Request.class);
                response = router.handle(request);
            } catch (JsonParseException e) {
                response = Response.error("BAD_REQUEST", "请求不是合法的 JSON");
            }
            out.write(JsonUtil.gson().toJson(response));
            out.newLine();
            out.flush();
        }
    } catch (IOException e) {
        LOG.log(Level.FINE, "客户端连接异常关闭：" + e.getMessage());
    }
}''',
        caption="代码 6-2 ClientHandler 单连接读写循环",
        size=7.6,
    )
    b.h2("6.3 请求路由与会话管理")
    b.para("`RequestRouter` 是服务端唯一接触协议与业务服务的类：对 `LOGIN` 之外的请求先通过 `SessionManager.require(token)` "
           "获取会话，再按 `action` 调用对应服务；捕获 `BusinessException` 后把异常的错误码与消息转换为失败响应。"
           "`SessionManager` 用 `ConcurrentHashMap` 保存 `token → Session`，令牌为去掉连字符的 UUID（32 位十六进制），"
           "登出即移除。协议对象 `Request`/`Response` 仅包含 action、token、data 与 success、code、message、data 字段。")

    b.h1("7 客户端核心代码")
    b.h2("7.1 ConsoleClient 交互设计")
    b.para("`ConsoleClient` 按登录角色显示不同菜单：学生/教师可见查询、提交预约、我的预约、取消、签到、归还与退出登录；"
           "管理员可见查询、全部预约、设备管理、维护登记、用户与信用管理。输入辅助方法统一处理数字校验、回车取消（`q`）、"
           "编号来源提示与异常数字重试；交互终端下使用 `Console.readPassword` 隐藏口令输入，非交互演示时通过环境变量 "
           "`LABRES_CLI_ECHO` 回显输入并以 `******` 代替口令。")
    b.code(
        '''/** 读取正整数的编号（如设备编号、预约编号、用户编号）；输入 0、q 或直接回车取消。 */
private long readPositiveId(String prompt) {
    while (true) {
        String text = readLine(prompt).trim();
        if (text.isEmpty() || isCancel(text) || "0".equals(text)) {
            throw new CancelOperationException();
        }
        try {
            long value = Long.parseLong(text);
            if (value < 0) {
                out.println("编号应为大于 0 的数字（如 1），请重新输入；输入 q 或 0 可取消。");
                continue;
            }
            return value;
        } catch (NumberFormatException e) {
            out.println("输入无效：“" + text + "”不是数字，请对照列表第一列的“编号”输入数字（如 1）；输入 q 可取消。");
        }
    }
}''',
        caption="代码 7-1 ConsoleClient 编号输入与取消机制（节选）",
        size=7.8,
    )
    b.h2("7.2 ServerConnection 同步通信")
    b.para("`ServerConnection` 在构造时建立 Socket 连接并包装 UTF-8 读写流；`send(action, token, data)` 组装 `Request`，"
           "写入一行 JSON、刷新输出流，再读取一行并反序列化为 `Response` 返回。若对端关闭连接则抛出 `IOException`，"
           "由 `ConsoleClient` 统一提示“与服务器通信失败”。")

    b.h1("8 运行验证与结果")
    b.h2("8.1 构建与测试结果")
    b.para("执行 `./mvnw clean test` 的结果为：12 个测试类共 59 个用例全部通过（30 个单元测试、29 个集成测试），"
           "`BUILD SUCCESS`，失败 0、错误 0，总耗时约 7 秒。测试日志保存在 `docs/evidence/final-test-run.txt`。")
    b.h2("8.2 核心功能演示摘要")
    b.para("在 `labres` 样例数据上运行真实客户端演示，主要结果如下：学生 `student01` 登录后筛选出 2 台固定设备、"
           "查看设备占用时段并为设备 1 预约次日 10:00–12:00 成功（预约号 #4）；`student02` 尝试预约设备 2 的 "
           "09:30–10:30 被拒绝并提示“该时段已被预约，请选择其他时段”，改约其他时段成功后取消；`student01` 归还一笔"
           "已超时 50 分钟的预约，系统返回“逾期分钟数：50，本次扣分：-5，当前信用分：95”；管理员 `admin` 新增设备 "
           "TAB-B201-03、登记设备 6 的维护时段、查看全部维护记录，并调整用户信用分后查询到对应流水。")
    b.figure(SHOTS / "screenshot_student_reserve.png", "图 8-1 学生端核心流程运行截图（节选）", max_width=12.6)
    b.figure(SHOTS / "screenshot_student_return.png", "图 8-2 归还逾期设备与信用分结算运行截图", max_width=12.6)

    b.selfcheck([
        ["领域模型", "体现继承、多态、封装与状态机迁移", "2.1–2.3 代码 2-1 至 2-3、表 2-1", "满足"],
        ["规则与策略", "预约校验与信用处罚以接口和策略实现", "3.1–3.2 代码 3-1、3-2", "满足"],
        ["业务服务", "登录、预约、归还、维护、定时任务核心逻辑完整", "4.1–4.5 代码 4-1 至 4-5", "满足"],
        ["数据访问", "DAO、事务模板、参数化 SQL、行锁与条件更新", "5.1–5.2 代码 5-1、5-2", "满足"],
        ["网络与多线程", "Socket 服务端、线程池、会话、定时任务有代码依据", "6.1–6.3 代码 6-1、6-2", "满足"],
        ["客户端", "命令行交互、提示、取消与协议封装说明清楚", "7.1–7.2 代码 7-1", "满足"],
        ["运行验证", "有真实构建、测试与运行结果", "8.1–8.2 图 8-1、8-2", "满足"],
    ])
    b.save(OUT_DIR / "03_核心代码说明书.docx", "实验室设备预约与管理系统 核心代码说明书", "Java程序设计综合课程设计 阶段三")


# ================================================================ 阶段 4：单元测试
def build_doc4():
    b = Builder("Java 程序设计综合课程设计 · 阶段四 单元测试报告")
    b.cover(
        "第 4 阶段交付文档",
        "单元测试报告",
        "—— 实验室设备预约与管理系统",
        [
            ("项目名称", "实验室设备预约与管理系统"),
            ("学生姓名", "张 浩"),
            ("学　　号", "250223101156"),
            ("班　　级", "25 级计算机科学与技术 1 班"),
            ("指导教师", "陈　艺"),
            ("完成日期", "2026 年 12 月"),
        ],
        "本文档对应课程设计任务链第 4 环节“单元测试”，记录测试策略、59 个单元与集成测试用例、关键测试代码、"
        "真实执行结果以及开发过程中发现的缺陷与复测情况。",
    )

    b.h1("1 测试目标与策略")
    b.h2("1.1 测试目标")
    b.para("测试围绕功能需求 F01–F08 与核心业务规则展开，重点验证三类内容：其一，业务规则在正常、边界与异常输入下的正确性"
           "（如 30 分钟对齐、角色配额、信用门槛、相邻与重叠时段、逾期扣分封顶）；其二，数据库访问、事务回滚与外键/CHECK "
           "约束在真实 MySQL 上的行为；其三，并发场景下预约、归还与定时任务的一致性与幂等性。")
    b.h2("1.2 测试策略")
    b.bullet("**单元测试（30 个）**：不连接数据库，直接针对领域模型、策略、工具类编写，执行快、定位准，覆盖多态配额、"
             "状态迁移、时间重叠边界、密码哈希与处罚计算等纯逻辑。")
    b.bullet("**集成测试（29 个）**：连接真实 MySQL 测试库 `labres_test`，覆盖 DAO 增删改查与约束、Service 事务与权限、"
             "定时任务、并发抢约与归还、Socket 端到端流程。")
    b.bullet("**固定时钟**：生产代码通过 `Clock` 注入当前时间；集成测试使用 `TestContexts.at(...)` 固定时间点，"
             "使签到宽限期、提前天数、逾期分钟数等不依赖真实系统时钟，测试可重复执行。")
    b.bullet("**命名规范**：单元测试用例编号 `UT-*`，集成测试用例编号 `IT-*`，每个测试方法使用 `@DisplayName` 描述测试意图，"
             "便于对照需求与缺陷。")
    b.h2("1.3 测试环境")
    b.table(
        ["项目", "版本 / 配置"],
        [
            ["操作系统", "Linux（Fedora）"],
            ["JDK 与构建", "OpenJDK 25 运行时 / OpenJDK 27 javac 编译，Maven 编译参数 release=17；Maven 3.9.9"],
            ["测试框架", "JUnit Jupiter 5.14.5（maven-surefire-plugin 3.7.0）"],
            ["数据库", "MySQL 26.10.0（Docker 容器 java-JDBC，端口 3306）"],
            ["测试库", "labres_test（与演示库 labres 隔离，测试前自动重建表）"],
            ["驱动与依赖", "MySQL Connector/J 26.10.0、Gson 2.15.0、Maven Shade 3.6.2"],
            ["执行命令", "./mvnw clean test"],
        ],
        widths=[3.2, 12.8],
        caption="表 1-1 测试环境",
    )
    b.h2("1.4 测试代码组织")
    b.para("测试源码位于 `src/test/java/edu/cjsy/labres`，共 12 个测试类与 3 个辅助类：`TestDatabase` 负责重建测试库并写入"
           "隔离数据；`TestFixture` 提供用户、实验室、设备等测试夹具；`TestContexts` 使用固定时钟装配被测服务。"
           "执行 `./mvnw test` 时，Surefire 依次运行测试类并输出每个类的用例数与耗时。")

    b.h1("2 单元测试用例（30 个）")
    b.h2("2.1 单元测试类概览")
    b.table(
        ["测试类", "用例数", "主要覆盖内容"],
        [
            ["PasswordUtilTest", "4", "PBKDF2 哈希格式、正确/错误口令、随机盐、非法与篡改哈希"],
            ["TimeUtilTest", "3", "时间格式化与解析、半小时对齐、区间重叠判定"],
            ["DomainModelTest", "3", "用户子类配额多态、工厂还原与信用分截断、设备多态费率与提示"],
            ["ReservationTest", "6", "预约创建、签到窗口、取消规则、归还规则、定时状态迁移、逾期分钟与重叠"],
            ["DefaultReservationPolicyTest", "10", "合法预约、停用设备、时间对齐、开放时段、提前天数、时长上限、信用门槛、有效预约上限、维护冲突、已有预约冲突"],
            ["DefaultPenaltyPolicyTest", "4", "未签到扣分、未逾期不扣、逾期不足一小时按一小时计、单次封顶 20 分"],
        ],
        widths=[4.0, 1.4, 10.6],
        caption="表 2-1 单元测试类与用例数",
    )
    b.h2("2.2 单元测试用例清单")
    unit_rows = [[d.split(" ")[0], cls, d.split(" ", 1)[1] if " " in d else d, "通过"] for cls, d, _ in UNIT_TESTS]
    b.table(["用例编号", "测试类", "测试内容（@DisplayName）", "结果"],
            unit_rows,
            widths=[1.7, 3.3, 8.8, 1.2],
            caption="表 2-2 单元测试用例清单（共 30 个）",
            font_size=8.0,
            aligns=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
                    WD_ALIGN_PARAGRAPH.CENTER],
            )
    b.h2("2.3 典型单元测试代码")
    b.para("以预约规则策略的“信用门槛”与“已有预约冲突”用例为例：测试使用构造器直接构造用户、设备、实验室、"
           "已有预约与 `ReservationContext`，断言合法边界（60 分、相邻时段、已取消预约）通过，非法边界（59 分、"
           "时段重叠、设备停用、超时长）抛出对应的业务异常，不依赖数据库与真实时间。")
    b.code(
        '''@Test
@DisplayName("UT-POL-07 信用分门槛：低于 60 拒绝，恰好 60 允许")
void creditThreshold() {
    ReservationContext lowCredit = context(studentWithCredit(59), fixedEquipment(),
            LAB_1, slot(10, 0), slot(11, 0), NOW, List.of(), List.of(), 0);
    assertValidation(() -> policy.validate(lowCredit), "低于预约门槛");

    ReservationContext exact = context(studentWithCredit(60), fixedEquipment(),
            LAB_1, slot(10, 0), slot(11, 0), NOW, List.of(), List.of(), 0);
    assertDoesNotThrow(() -> policy.validate(exact));
}

@Test
@DisplayName("UT-POL-10 已有预约冲突：重叠/包含拒绝，相邻与已取消/已完成通过")
void existingReservationConflicts() {
    Reservation blocking = reservation(RESERVED, slot(10, 0), slot(11, 0));
    assertConflict(() -> policy.validate(context(student(), fixedEquipment(), LAB_1,
            slot(10, 30), slot(11, 30), NOW, List.of(blocking), List.of(), 0)), "已被预约");
    assertDoesNotThrow(() -> policy.validate(context(student(), fixedEquipment(), LAB_1,
            slot(11, 0), slot(12, 0), NOW, List.of(blocking), List.of(), 0)));
}''',
        caption="代码 2-1 DefaultReservationPolicyTest 典型用例（节选）",
        size=7.6,
    )
    b.figure(SHOTS / "screenshot_tests.png", "图 2-1 Maven 全量测试执行结果（59 个用例全部通过）", max_width=14.6)

    b.h1("3 集成测试用例（29 个）")
    b.h2("3.1 集成测试类概览")
    b.table(
        ["测试类", "用例数", "主要覆盖内容"],
        [
            ["DaoIntegrationTest", "6", "UserDao/LabDao/EquipmentDao/ReservationDao/MaintenanceDao/CreditLogDao 的 CRUD、联表、条件更新、约束与事务回滚"],
            ["ReservationServiceIntegrationTest", "9", "正常预约、冲突与相邻时段、低信用/停用/维护拦截、取消、签到窗口、按时与逾期归还、固定设备费率与信用下限、登录认证"],
            ["AdminServiceIntegrationTest", "3", "设备新增/修改/启停用与权限、维护登记与冲突、信用分调整与流水"],
            ["SchedulerIntegrationTest", "2", "未签到自动标记与扣分幂等、逾期标记与归还结算"],
            ["ConcurrencyIntegrationTest", "4", "10 线程抢同一时段、5 线程同时归还、同一用户两笔并发归还、同一用户并发预约不超过上限"],
            ["SocketServerIntegrationTest", "5", "心跳与登录鉴权、学生端到端、管理员端到端、Socket 归还逾期、5 客户端并发抢约"],
        ],
        widths=[4.5, 1.3, 10.2],
        caption="表 3-1 集成测试类与用例数",
    )
    b.h2("3.2 集成测试用例清单")
    it_rows = [[d.split(" ")[0], cls, d.split(" ", 1)[1] if " " in d else d, "通过"] for cls, d, _ in INTEGRATION_TESTS]
    b.table(["用例编号", "测试类", "测试内容（@DisplayName）", "结果"],
            it_rows,
            widths=[1.8, 3.7, 8.3, 1.2],
            caption="表 3-2 集成测试用例清单（共 29 个）",
            font_size=7.8,
            aligns=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
                    WD_ALIGN_PARAGRAPH.CENTER],
            )
    b.h2("3.3 关键集成测试代码")
    b.para("并发抢约测试用 10 个线程同时预约同一设备同一时段，使用 `CountDownLatch` 让线程同时起跑，"
           "统计成功数与冲突数；并发归还测试用 5 个线程同时归还同一笔逾期预约，断言仅 1 次成功且信用分只扣一次。")
    b.code(
        '''@Test
@DisplayName("IT-CONC-01 10 个用户并发预约同一设备同一时段，仅 1 人成功")
void concurrentReserveSameSlotOnlyOneSucceeds() throws Exception {
    LocalDateTime start = NOW.plusDays(1).withHour(10).withMinute(0).withNano(0);
    LocalDateTime end = start.plusHours(1);
    Long[] userIds = createUsers(10);
    CountDownLatch ready = new CountDownLatch(10);
    CountDownLatch go = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(10);
    List<Future<Boolean>> futures = new ArrayList<>();
    for (long userId : userIds) {
        futures.add(pool.submit(() -> {
            ready.countDown();
            go.await();
            try {
                service.reserve(userId, fx.fixedEquipmentId(), start, end);
                return true;
            } catch (ConflictException e) {
                return false;
            }
        }));
    }
    ready.await();
    go.countDown();
    long success = 0;
    for (Future<Boolean> f : futures) {
        if (f.get(10, TimeUnit.SECONDS)) {
            success++;
        }
    }
    pool.shutdownNow();
    assertEquals(1, success);
    assertEquals(1, countReservationsAt(fx.fixedEquipmentId(), start, end));
}''',
        caption="代码 3-1 ConcurrencyIntegrationTest 并发抢约测试（节选）",
        size=7.4,
    )

    b.h1("4 测试执行与结果分析")
    b.h2("4.1 执行结果")
    b.para("执行 `./mvnw clean test`，59 个用例全部通过（30 个单元测试 + 29 个集成测试），失败 0、错误 0、跳过 0，"
           "构建结果为 `BUILD SUCCESS`。测试日志见 `docs/evidence/final-test-run.txt`，运行时截图见图 2-1。")
    b.table(
        ["统计项", "数值"],
        [
            ["测试类总数", "12 个（6 个单元测试类 + 6 个集成测试类）"],
            ["测试用例总数", "59 个"],
            ["单元测试", "30 个，全部通过"],
            ["集成测试", "29 个，全部通过"],
            ["失败 / 错误 / 跳过", "0 / 0 / 0"],
            ["构建结果", "BUILD SUCCESS"],
            ["执行耗时", "约 7.0 秒（Maven 全量 clean test）"],
        ],
        widths=[4.0, 12.0],
        caption="表 4-1 测试结果统计",
    )
    b.h2("4.2 需求覆盖情况")
    b.table(
        ["功能编号", "功能名称", "主要覆盖用例"],
        [
            ["F01", "登录与角色权限", "IT-AUTH-01、IT-SOCK-01、IT-SOCK-03、UT-PWD-01 至 04"],
            ["F02", "实验室与设备查询", "IT-DAO-02、IT-RES-01、IT-SOCK-02、UT-DOM-02、UT-DOM-03"],
            ["F03", "提交预约", "UT-POL-01 至 10、IT-RES-02、IT-RES-03、IT-CONC-01、IT-CONC-04、IT-SOCK-02、IT-SOCK-05"],
            ["F04", "取消预约", "UT-RES-03、IT-RES-04、IT-SOCK-02"],
            ["F05", "预约查询", "IT-RES-01、IT-DAO-03、IT-DAO-04、IT-SOCK-02、IT-SOCK-04"],
            ["F06", "签到 / 归还", "UT-RES-02、UT-RES-04、UT-RES-05、UT-RES-06、IT-RES-05 至 08、IT-SOCK-04、IT-TASK-01、IT-TASK-02"],
            ["F07", "信用与资格管理", "UT-PEN-01 至 04、IT-RES-07、IT-RES-08、IT-ADM-03、IT-CONC-02、IT-CONC-03、IT-TASK-01"],
            ["F08", "设备与维护管理", "UT-DOM-01 至 03、UT-POL-09、IT-ADM-01 至 03、IT-DAO-06、IT-SOCK-03"],
        ],
        widths=[1.6, 2.8, 11.6],
        caption="表 4-2 功能需求与测试用例覆盖矩阵",
    )

    b.h1("5 缺陷记录与复测")
    b.para("开发与测试过程中实际发现并修复了 4 个缺陷，均保留现象、定位过程、修复措施与复测结果；"
           "其中 D02 由并发测试稳定复现，修复前日志保存在 `docs/evidence/before-fix-concurrency.txt`。")
    t = REPORT_TABLES[20]
    b.table(t[0], t[1:], widths=[2.4, 4.2, 4.2, 3.4, 3.2], caption="表 5-1 缺陷记录与复测",
            font_size=7.9)
    b.h2("5.1 典型缺陷分析：并发突破有效预约上限（D02）")
    b.para("并发用例“同一用户并发预约不同设备不同时段，有效预约数不得超过上限 2 个”最初得到 5 个成功结果。"
           "分析发现：原实现只对设备行加锁，不同设备的请求锁的是不同行，彼此可以并行进入校验；"
           "`countActiveByUser` 在各自事务中读到 0，于是都通过了“有效预约数 < 2”的检查。修复方式是在预约事务内"
           "先锁定用户行（`userDao.lockById(userId)`）再锁设备行（`equipmentDao.lockById(equipmentId)`），"
           "固定加锁顺序避免死锁，使同一用户的预约检查串行化。修复后该用例稳定得到 2 成功、3 冲突，"
           "全量 59 个用例持续通过。")
    b.para("其余缺陷：D01 为可空外键读取顺序错误，先取 `reservation_id` 并立即判断 `wasNull()`；D03 为测试数据含纳秒"
           "导致 MySQL DATETIME 舍入引起偶发失败，改用整分钟时间后稳定；D04 为演示发现客户端实验室编号显示为 1.0，"
           "调整数字读取方法后显示为整数。")

    b.h1("6 测试结论与局限")
    b.para("59 个用例全部通过，覆盖 8 项功能与核心边界、异常、并发场景，证明系统在当前需求下行为正确、并发控制有效、"
           "数据库约束与事务回滚可靠；缺陷记录与修复过程可追溯。")
    b.para("测试局限：一是未进行百级并发与长时间稳定性压测，只验证了 5–10 线程的功能性并发；二是未引入 JaCoCo 统计"
           "行覆盖率；三是未对断网重连、服务端异常退出等故障注入；四是命令行客户端以自动化输入方式验证为主，"
           "未穷举所有人工交互路径。后续可补充压力测试、覆盖率门禁与故障注入用例。")

    b.selfcheck([
        ["测试范围", "覆盖全部功能点与边界/异常/并发场景", "表 2-2、表 3-2、表 4-2", "满足"],
        ["单元测试", "30 个纯内存用例，覆盖领域、策略与工具", "2.1–2.3", "满足"],
        ["集成测试", "29 个用例连接真实 MySQL 测试库验证", "3.1–3.3", "满足"],
        ["测试结果", "有真实命令输出、日志与截图", "4.1 表 4-1、图 2-1、代码 4.1", "满足"],
        ["缺陷管理", "记录现象、原因、修复与复测", "5 章表 5-1、5.1", "满足"],
        ["测试结论", "结论明确并如实说明局限", "6 章", "满足"],
    ])
    b.save(OUT_DIR / "04_单元测试报告.docx", "实验室设备预约与管理系统 单元测试报告", "Java程序设计综合课程设计 阶段四")


# ================================================================ 阶段 5：规范代码
def build_doc5():
    b = Builder("Java 程序设计综合课程设计 · 阶段五 代码规范与质量报告")
    b.cover(
        "第 5 阶段交付文档",
        "代码规范与质量报告",
        "—— 实验室设备预约与管理系统",
        [
            ("项目名称", "实验室设备预约与管理系统"),
            ("学生姓名", "张 浩"),
            ("学　　号", "250223101156"),
            ("班　　级", "25 级计算机科学与技术 1 班"),
            ("指导教师", "陈　艺"),
            ("完成日期", "2026 年 12 月"),
        ],
        "本文档对应课程设计任务链第 5 环节“规范代码”，从命名、格式、注释、异常处理、资源管理、安全编码、"
        "面向对象设计与重构记录等方面报告项目代码规范的执行情况。",
    )

    b.h1("1 概述")
    b.h2("1.1 规范依据")
    b.para("项目编码遵循 Java 通用编码规范（Oracle Code Conventions 的基本约定与阿里巴巴 Java 开发手册的核心条款），"
           "并结合本项目约定形成以下要求：UTF-8 编码、4 空格缩进、包名小写、类名大驼峰、方法与变量小驼峰、常量全大写下划线、"
           "接口以能力命名、实现类以 `Impl` 或 `Jdbc` 为后缀、关键类与方法编写 Javadoc 或中文注释、"
           "所有数据库资源使用 try-with-resources 关闭、禁止拼接 SQL、业务异常层次化。")
    b.h2("1.2 检查方式")
    b.para("本阶段未引入 Checkstyle、SpotBugs 等静态检查工具，采用“编译器警告 + 自编脚本统计 + 人工走查”的方式检查："
           "使用 `javac --release 17`（经 Maven 编译）确认无编译错误；使用脚本统计制表符、超长行、TODO 标记与注释行数；"
           "按包逐类走查命名、异常处理、资源关闭与注释覆盖情况，检查结果均为项目实际统计值。")

    b.h1("2 代码规模与结构")
    b.h2("2.1 总体规模")
    b.para("主代码共 76 个 Java 源文件、4895 行；测试代码共 15 个源文件（12 个测试类、3 个测试辅助类）、2152 行；"
           "按包统计如表 2-1 所示。代码规模适中，类职责单一，最大的业务实现类为 `ReservationServiceImpl`（约 200 行），"
           "未出现超长类或超大方法。")
    b.table(
        ["包名", "文件数", "代码行数", "主要职责"],
        [
            ["client", "3", "866", "命令行客户端与 Socket 连接封装"],
            ["config", "1", "93", "应用上下文与依赖装配"],
            ["dao", "9", "284", "DAO 接口、工厂、连接与事务管理"],
            ["dao.impl", "6", "763", "JDBC 数据访问实现"],
            ["domain", "17", "830", "领域实体、枚举、继承体系与工厂"],
            ["exception", "7", "72", "业务异常层次"],
            ["protocol", "3", "155", "行分隔 JSON 协议对象与工具"],
            ["server", "6", "657", "TCP 服务端、路由、会话与响应映射"],
            ["service", "5", "100", "业务服务接口与 DTO"],
            ["service.impl", "5", "671", "业务服务实现（含锁定、事务与定时任务）"],
            ["service.notify", "3", "32", "通知接口与两种实现"],
            ["service.policy", "5", "156", "预约规则与处罚策略"],
            ["service.support", "1", "17", "设备级锁管理器"],
            ["util", "3", "187", "配置、密码哈希与时间工具"],
            ["合计", "76", "4895", "—"],
        ],
        widths=[3.4, 1.3, 1.6, 9.7],
        caption="表 2-1 主代码包规模统计（按源码实际行数统计）",
        font_size=8.4,
        aligns=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT],
    )

    b.h1("3 命名规范")
    b.para("项目按 Java 约定统一命名，主要命名规则与项目中的实际示例如表 3-1 所示。")
    b.table(
        ["语法元素", "命名规则", "项目中的示例"],
        [
            ["包", "全部小写，按组织与功能分层", "`edu.cjsy.labres.service.policy`、`edu.cjsy.labres.dao.impl`"],
            ["类 / 枚举", "大驼峰 UpperCamelCase，名词或名词短语", "`ReservationServiceImpl`、`FixedEquipment`、`ReservationStatus`"],
            ["接口", "大驼峰，表达能力或角色", "`ReservationPolicy`、`PenaltyPolicy`、`NotificationSender`、`UserDao`"],
            ["实现类", "接口名 + `Impl` 或 `Jdbc` 前缀", "`DefaultReservationPolicy`、`JdbcUserDao`、`AuthServiceImpl`"],
            ["方法", "小驼峰，动词或动词短语", "`reserve`、`checkIn`、`findBlockingByEquipment`、`applyCreditDelta`"],
            ["布尔方法", "以 `is` / `can` 开头", "`isAvailable`、`isBlocking`、`canReserveByCredit`、`isOwnedBy`"],
            ["常量", "全大写下划线", "`NO_SHOW_PENALTY`、`SLOT_MINUTES`、`MAX_OVERDUE_PENALTY`、`MAX_ACTIVE`"],
            ["变量 / 参数", "小驼峰，见名知意", "`equipmentId`、`overdueMinutes`、`activeCount`、`creditAfter`"],
            ["异常类", "名词 + `Exception`", "`ValidationException`、`ConflictException`、`AuthException`"],
        ],
        widths=[2.2, 5.2, 8.6],
        caption="表 3-1 命名规范与示例",
        font_size=8.4,
    )

    b.h1("4 代码格式与排版")
    b.bullet("**编码与缩进**：全部源文件使用 UTF-8 编码与 4 个空格缩进；脚本统计 76 个主代码文件中含制表符的文件数为 0。")
    b.bullet("**行宽**：统计方法确保所有代码行不超过 120 字符（检查中发现的 3 处超长行已折行，当前最长行不超过 115 字符）。")
    b.bullet("**大括号与空行**：类、方法、条件与循环均使用 K&R 风格，`if/for/try` 即使只有一条语句也使用大括号；"
             "成员之间、方法之间、逻辑段落之间保留空行，方法内部按“参数校验—业务处理—返回”分段。")
    b.bullet("**导入语句**：不使用通配符导入（`import java.util.*` 未出现），仅导入实际使用的类；`java.*` 与第三方包分组排列。")
    b.bullet("**方法长度**：单个方法一般不超过 60 行，复杂方法拆分为私有辅助方法（如 `ReservationTaskServiceImpl` 将未签到与逾期拆为两个私有方法）。")

    b.h1("5 注释与文档")
    b.para("主代码中含注释或 Javadoc 的行约 187 行，且集中在类头、关键方法与复杂业务逻辑处，避免无意义注释；"
           "所有公开类与关键业务方法均说明职责、业务规则或并发原因。典型注释如下：")
    b.code(
        '''/**
 * 设备级可重入锁管理器：同一台设备的预约/维护登记在 JVM 内串行执行，
 * 减少数据库行锁竞争；跨进程的最终一致性仍由数据库 SELECT ... FOR UPDATE 保证。
 */
public class EquipmentLockManager { ... }

/**
 * 编程式事务模板：在同一个连接上执行一组 DAO 操作，正常提交、异常回滚。
 * 事务边界位于业务层，DAO 只关注单条 SQL。
 */
public class TransactionManager { ... }

// 先锁用户行，再锁设备行（FOR UPDATE），固定锁顺序
User user = dao.userDao().lockById(userId).orElseThrow();
dao.equipmentDao().lockById(equipmentId).orElseThrow();''',
        caption="代码 5-1 类注释与关键逻辑注释示例（节选）",
        size=7.8,
    )

    b.h1("6 异常处理与日志")
    b.h2("6.1 业务异常层次")
    b.para("项目定义 `BusinessException` 作为所有业务异常的基类，并派生六种具体异常，每个异常携带错误码，"
           "由 `RequestRouter` 统一转换为协议中的 `code` 与 `message`。")
    b.table(
        ["异常类", "错误码", "使用场景"],
        [
            ["ValidationException", "VALIDATION_ERROR", "参数为空、格式错误、时间未对齐、超时长、信用不足等"],
            ["ConflictException", "CONFLICT", "设备停用、时段冲突、维护冲突、状态不允许迁移等"],
            ["NotFoundException", "NOT_FOUND", "用户、设备、预约等实体不存在"],
            ["AuthException", "AUTH_FAILED", "用户名或口令为空、登录失败、令牌无效"],
            ["PermissionException", "FORBIDDEN", "非管理员执行管理操作、非本人操作预约"],
            ["DataAccessException", "INTERNAL_ERROR", "JDBC 访问异常、约束违反等数据访问错误"],
        ],
        widths=[3.6, 3.2, 9.2],
        caption="表 6-1 业务异常与错误码映射",
    )
    b.h2("6.2 异常处理原则")
    b.bullet("业务校验失败一律抛出对应 `BusinessException` 子类，不返回 null 或错误字符串，避免调用方遗漏判断。")
    b.bullet("`RequestRouter` 在最外层捕获 `BusinessException` 并转换为失败响应；未知异常记录 `SEVERE` 日志并返回"
             "“服务器内部错误”，不把堆栈信息暴露给客户端。")
    b.bullet("定时任务与连接处理对单个任务/连接捕获异常并记录日志，防止线程意外终止影响其他请求。")
    b.bullet("异常不被静默吞掉：`TransactionManager` 回滚失败时以 `addSuppressed` 保留原因，`PasswordUtil` 对非法哈希"
             "返回 `false` 而不抛出异常，符合认证接口的安全要求。")
    b.h2("6.3 日志")
    b.para("服务端使用 JDK 自带的 `java.util.logging` 记录服务端启动、关闭、连接异常与定时任务失败；日志只记录异常类别与"
           "必要上下文，不输出口令、令牌与完整的个人敏感信息；客户端面向用户输出统一使用 `[成功]`、`[失败]`、`[提示]` 前缀。")

    b.h1("7 资源管理与事务")
    b.para("所有 JDBC 资源（`Connection`、`PreparedStatement`、`ResultSet`）、Socket 与流均使用 try-with-resources 自动关闭；"
           "事务模板在 `finally` 风格的 try/catch 中回滚；JVM 锁在 `finally` 中释放。典型实现如下：")
    b.code(
        '''try (Connection connection = DBUtil.getConnection()) {
    connection.setAutoCommit(false);
    try {
        T result = action.apply(connection);
        connection.commit();
        return result;
    } catch (SQLException | RuntimeException e) {
        rollbackQuietly(connection, e);
        throw e;
    }
}''',
        caption="代码 7-1 连接与事务的资源关闭（TransactionManager 节选）",
        size=8.0,
    )
    b.para("DAO 中的 `PreparedStatement` 与 `ResultSet` 同样在 try-with-resources 中创建；`ClientHandler` 将 Socket、"
           "BufferedReader、BufferedWriter 放在同一个 try-with-resources 中，连接断开时自动释放。")

    b.h1("8 安全编码")
    b.table(
        ["安全项", "规范要求", "本项目实现"],
        [
            ["口令存储", "不得明文或可逆加密存储，使用慢哈希与随机盐", "`PasswordUtil` 使用 PBKDF2WithHmacSHA256，120000 次迭代、"
             "16 字节随机盐、256 位密钥，存储格式 `pbkdf2$迭代$盐$密钥`"],
            ["SQL 注入", "禁止拼接用户输入，使用参数化查询", "全部 DAO 使用 `PreparedStatement` 与 `?` 占位符"],
            ["认证与会话", "登录后使用随机令牌并校验，登出失效", "`SessionManager` 使用 32 位随机 UUID 令牌；除 `LOGIN`/`PING` 外均需有效 token"],
            ["授权", "按角色和归属校验操作权限", "管理操作经 `requireAdmin`，取消/签到/归还经 `requireOwner` 或所有权判断"],
            ["信息泄露", "认证失败不区分具体原因，响应不返回敏感字段", "用户名不存在与口令错误统一提示；响应不包含 `passwordHash`；"
             "内部异常统一返回通用错误"],
            ["配置安全", "凭据不硬编码到源码，支持外部覆盖", "数据库配置在 `db.properties`，支持 `LABRES_DB_*` 环境变量覆盖；"
             "仓库无真实生产密码"],
        ],
        widths=[2.3, 5.4, 8.3],
        caption="表 8-1 安全编码规范执行情况",
        font_size=8.2,
    )

    b.h1("9 面向对象与可维护性")
    b.bullet("**封装**：实体字段全部私有，`Reservation`、`Equipment` 等不提供任意 setter，状态只能通过 `checkIn`、`cancel`、"
             "`finish`、`changeStatus` 等受控方法修改并在方法内校验前置条件。")
    b.bullet("**继承与多态**：`User` 与 `Equipment` 两套抽象基类把角色配额与设备费率交给子类实现，"
             "策略层不写角色/类型判断分支。")
    b.bullet("**接口与依赖倒置**：规则、处罚、通知、DAO 均以接口注入；`AppContext` 集中装配，便于替换实现与测试。")
    b.bullet("**工厂**：`UserFactory`、`EquipmentFactory` 根据数据库中的角色/类型枚举还原具体子类；`DaoFactory` 统一创建 DAO。")
    b.bullet("**避免魔法值**：时间粒度 `SLOT_MINUTES=30`、扣分常量、角色配额等均定义为命名常量；签到宽限期、线程池大小等"
             "通过配置读取。")
    b.bullet("**幂等与一致性**：状态变更使用条件更新并检查影响行数；信用分变动与流水在同一事务中完成。")

    b.h1("10 重构与质量改进记录")
    b.para("开发与测试过程中根据走查、测试失败与演示反馈进行了若干重构与改进，主要记录如表 10-1 所示。")
    b.table(
        ["编号", "问题 / 改进点", "处理措施", "验证结果"],
        [
            ["R01 / D01", "可空外键 `reservation_id` 读取时 `wasNull()` 调用顺序不当，可能被还原为 0", "先读取该列到局部变量并立即调用 `wasNull()`，再读取其余列",
             "IT-DAO-05 断言 `reservationId == null` 通过"],
            ["R02 / D02", "并发预约不同设备时突破用户有效预约上限", "在预约事务中先锁用户行再锁设备行，固定加锁顺序",
             "IT-CONC-04 稳定为 2 成功 3 冲突；修复前日志留存"],
            ["R03 / D03", "测试时间含纳秒导致 MySQL DATETIME 舍入，Socket 测试偶发失败", "测试数据时间统一使用整分钟（`withNano(0)`）",
             "反复运行用例与全量测试均通过"],
            ["R04 / D04", "客户端显示实验室编号为 `1.0`", "数字解析统一返回整数形式，修复编号输出",
             "演示记录与截图确认显示为整数"],
            ["R05", "命令行客户端提示不明确、子功能无法中途退出", "为每个子功能增加标题与输入说明，编号步骤说明编号来源，支持 `q`/`0`/回车取消返回主菜单",
             "真实交互演示验证通过；主菜单 `h` 可重显"],
            ["R06", "个别代码行超过 120 字符", "对超长行按语义折行并重新编译", "脚本统计无超过 120 字符的代码行"],
        ],
        widths=[1.7, 4.0, 5.8, 4.5],
        caption="表 10-1 重构与质量改进记录",
        font_size=8.0,
    )

    b.h1("11 规范自检表")
    b.table(
        ["检查项", "规范要求", "检查方法", "实测情况", "结论"],
        [
            ["命名", "包、类、方法、常量、接口命名符合约定", "逐包走查", "符合表 3-1 规则，无拼音/无意义命名", "通过"],
            ["缩进与编码", "UTF-8、4 空格、无 Tab", "脚本扫描 76 个源文件", "含 Tab 文件数 0", "通过"],
            ["行宽", "单行不超过 120 字符", "脚本扫描并折行", "超长行已折行，当前全部 ≤120 字符", "通过"],
            ["未完成标记", "无 TODO/FIXME 遗留", "脚本搜索", "TODO/FIXME/XXX 均为 0", "通过"],
            ["注释", "类与关键方法有说明，注释与代码一致", "人工走查", "类头 Javadoc 与关键逻辑注释齐全", "通过"],
            ["异常处理", "业务异常层次化，不吞异常", "人工走查 + 测试", "6 类业务异常统一映射错误码；未捕获异常记日志", "通过"],
            ["资源关闭", "JDBC/Socket/流使用 try-with-resources", "代码走查", "DAO、事务模板、ClientHandler 均使用 try-with-resources", "通过"],
            ["SQL 安全", "全部参数化，禁止拼接", "逐 DAO 检查", "全部使用 PreparedStatement 占位符", "通过"],
            ["安全", "口令哈希、会话、越权校验、配置外置", "走查 + 认证/权限测试", "PBKDF2、32 位令牌、角色/归属校验、环境变量覆盖", "通过"],
            ["测试", "关键逻辑有自动化测试覆盖", "mvnw clean test", "59 个用例全部通过", "通过"],
        ],
        widths=[1.9, 4.2, 3.0, 5.2, 1.7],
        caption="表 11-1 代码规范自检表",
        font_size=8.0,
    )

    b.h1("12 持续改进计划")
    b.para("当前规范检查以人工走查与脚本统计为主，后续可引入 Checkstyle（命名、缩进、行宽、导入顺序）与 SpotBugs"
           "（空指针、资源泄漏、并发风险）作为构建插件，在 `mvn verify` 阶段自动检查；引入 JaCoCo 生成行覆盖率报告并设定"
           "覆盖率门槛；引入 SLF4J + Logback 统一日志格式；将 DAO 连接改为 HikariCP 连接池并补充连接泄漏监测。")

    b.selfcheck([
        ["命名规范", "包/类/接口/方法/常量/异常命名统一", "3 章表 3-1", "满足"],
        ["格式规范", "UTF-8、4 空格、无 Tab、行宽 ≤120", "4 章、11 章自检表", "满足"],
        ["注释文档", "类与关键方法有 Javadoc 或中文注释", "5 章代码 5-1", "满足"],
        ["异常与日志", "异常层次化、错误码统一、日志不泄敏感信息", "6 章表 6-1", "满足"],
        ["资源管理", "JDBC/Socket/流自动关闭、事务回滚", "7 章代码 7-1", "满足"],
        ["安全编码", "口令哈希、参数化 SQL、鉴权、配置脱敏", "8 章表 8-1", "满足"],
        ["重构记录", "真实问题有改进措施与验证结果", "10 章表 10-1", "满足"],
    ])
    b.save(OUT_DIR / "05_代码规范与质量报告.docx", "实验室设备预约与管理系统 代码规范与质量报告", "Java程序设计综合课程设计 阶段五")


# ================================================================ 阶段 6：最终文档
def build_doc6():
    # 最终文档采用清理后的完整课程设计报告，复制到交付目录并统一封面元数据
    from shutil import copy2
    dst = OUT_DIR / "06_最终文档_实验室设备预约与管理系统.docx"
    copy2(REPORT, dst)
    doc = Document(str(dst))
    # 更新说明性封面字段：保持原报告结构，仅补写一句阶段标识到文档属性主题
    doc.core_properties.subject = "Java程序设计综合课程设计 最终报告"
    doc.core_properties.title = "实验室设备预约与管理系统 作品设计报告"
    doc.core_properties.author = "张浩"
    doc.core_properties.last_modified_by = "张浩"
    doc.core_properties.comments = ""
    doc.save(str(dst))
    print("saved", dst.name)


if __name__ == "__main__":
    build_doc1()
    build_doc2()
    build_doc3()
    build_doc4()
    build_doc5()
    build_doc6()
