#!/usr/bin/env python3
"""根据模板生成《实验室设备预约与管理系统》课程设计报告。"""
from copy import deepcopy
from pathlib import Path

from PIL import Image
from docx import Document
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

ROOT = Path(__file__).resolve().parents[2]
TEMPLATE = ROOT / "Java程序设计综合课程设计_学生作品设计报告模板.docx"
OUTPUT = ROOT / "250223101156_张浩_实验室设备预约与管理系统.docx"
DIAGRAMS = ROOT / "docs" / "diagrams"
SHOTS = ROOT / "docs" / "screenshots"

doc = Document(str(TEMPLATE))

# ---------------------------------------------------------------- 基础工具


def _style(name, fallback="Normal"):
    try:
        return doc.styles[name]
    except KeyError:
        return doc.styles[fallback]


def _add_rich_text(paragraph, text, size=None, bold=False, color=None):
    """支持 **加粗**、`代码` 标记与 \n 换行。"""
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


def para(text, indent=True, size=None, align=None, space_after=3, bold=False, keep_next=False):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = 1.5
    pf.space_before = Pt(0)
    pf.space_after = Pt(space_after)
    if indent:
        pf.first_line_indent = Pt(24)
    if align:
        p.alignment = align
    pf.keep_with_next = keep_next
    _add_rich_text(p, text, size=size, bold=bold)
    return p


def bullet(text, size=None):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = 1.5
    pf.space_before = Pt(0)
    pf.space_after = Pt(2)
    pf.left_indent = Pt(24)
    pf.first_line_indent = Pt(-12)
    _add_rich_text(p, "• " + text, size=size)
    return p


def h1(text):
    p = doc.add_paragraph(text, style="Heading 1")
    return p


def h2(text):
    p = doc.add_paragraph(text, style="Heading 2")
    return p


def h3(text):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.space_before = Pt(6)
    pf.space_after = Pt(2)
    pf.keep_with_next = True
    r = p.add_run(text)
    r.bold = True
    r.font.size = Pt(12)
    return p


def caption(text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    pf = p.paragraph_format
    pf.space_before = Pt(2)
    pf.space_after = Pt(8)
    pf.line_spacing = 1.0
    r = p.add_run(text)
    r.font.size = Pt(10.5)
    r.bold = True
    return p


def table_caption(text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    pf = p.paragraph_format
    pf.space_before = Pt(6)
    pf.space_after = Pt(2)
    pf.line_spacing = 1.0
    pf.keep_with_next = True
    r = p.add_run(text)
    r.font.size = Pt(10.5)
    r.bold = True
    return p


def _shade(cell, fill):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def _set_cell(cell, text, bold=False, size=9, align=WD_ALIGN_PARAGRAPH.LEFT):
    cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
    paragraphs = cell.paragraphs
    p = paragraphs[0]
    for extra in paragraphs[1:]:
        extra._p.getparent().remove(extra._p)
    lines = str(text).split("\n")
    for idx, line in enumerate(lines):
        target = p if idx == 0 else cell.add_paragraph()
        target.style = _style("表格文字")
        target.alignment = align
        pf = target.paragraph_format
        pf.space_before = Pt(1)
        pf.space_after = Pt(1)
        pf.line_spacing = 1.15
        _add_rich_text(target, line, size=size, bold=bold)


def add_table(headers, rows, widths, caption_text=None, font_size=9, header_size=9,
              col_align=None, header_fill="E8EDF2"):
    if caption_text:
        table_caption(caption_text)
    n_cols = len(headers)
    table = doc.add_table(rows=1 + len(rows), cols=n_cols)
    table.style = _style("Table Grid")
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    tbl_pr = table._tbl.tblPr
    layout = OxmlElement("w:tblLayout")
    layout.set(qn("w:type"), "fixed")
    tbl_pr.append(layout)
    # 表格宽度
    tbl_w = tbl_pr.find(qn("w:tblW"))
    if tbl_w is None:
        tbl_w = OxmlElement("w:tblW")
        tbl_pr.append(tbl_w)
    tbl_w.set(qn("w:w"), str(int(sum(widths) * 567)))
    tbl_w.set(qn("w:type"), "dxa")
    # 固定布局下必须同步设置表格网格列宽，否则部分渲染器按等宽显示
    grid_cols = table._tbl.tblGrid.findall(qn("w:gridCol"))
    for gc, w in zip(grid_cols, widths):
        gc.set(qn("w:w"), str(int(w * 567)))
    # 表头重复 + 行内禁止跨页拆分
    for ri, row in enumerate(table.rows):
        tr_pr = row._tr.get_or_add_trPr()
        cant = OxmlElement("w:cantSplit")
        tr_pr.append(cant)
        if ri == 0:
            th = OxmlElement("w:tblHeader")
            th.set(qn("w:val"), "true")
            tr_pr.append(th)
    for ri in range(len(table.rows)):
        for ci in range(n_cols):
            table.rows[ri].cells[ci].width = Cm(widths[ci])
    for ci, h in enumerate(headers):
        cell = table.rows[0].cells[ci]
        _shade(cell, header_fill)
        _set_cell(cell, h, bold=True, size=header_size, align=WD_ALIGN_PARAGRAPH.CENTER)
    for ri, row in enumerate(rows):
        for ci in range(n_cols):
            cell = table.rows[ri + 1].cells[ci]
            align = WD_ALIGN_PARAGRAPH.LEFT
            if col_align and ci < len(col_align):
                align = col_align[ci]
            _set_cell(cell, row[ci], size=font_size, align=align)
    # 表后空一点
    spacer = doc.add_paragraph()
    spacer.paragraph_format.space_after = Pt(2)
    spacer.paragraph_format.line_spacing = 1.0
    _add_rich_text(spacer, "", size=2)
    return table


def figure(path, caption_text, max_width=15.5, max_height=19.8):
    w, h = Image.open(path).size
    width = min(max_width, max_height * w / h)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    pf = p.paragraph_format
    pf.space_before = Pt(4)
    pf.space_after = Pt(2)
    pf.line_spacing = 1.0
    pf.keep_with_next = True
    run = p.add_run()
    run.add_picture(str(path), width=Cm(width))
    caption(caption_text)


def code_block(lines, size=8.5, title=None):
    if isinstance(lines, str):
        lines = lines.split("\n")
    if title:
        table_caption(title)
    table = doc.add_table(rows=1, cols=1)
    table.style = _style("Table Grid")
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    _tbl_pr = table._tbl.tblPr
    _tbl_w = OxmlElement("w:tblW")
    _tbl_w.set(qn("w:w"), str(int(16.0 * 567)))
    _tbl_w.set(qn("w:type"), "dxa")
    _tbl_pr.append(_tbl_w)
    _layout = OxmlElement("w:tblLayout")
    _layout.set(qn("w:type"), "fixed")
    _tbl_pr.append(_layout)
    cell = table.rows[0].cells[0]
    cell.width = Cm(16.0)
    _shade(cell, "F6F8FA")
    tr_pr = table.rows[0]._tr.get_or_add_trPr()
    tr_pr.append(OxmlElement("w:cantSplit"))
    grid_col = table._tbl.tblGrid.find(qn("w:gridCol"))
    if grid_col is not None:
        grid_col.set(qn("w:w"), str(int(16.0 * 567)))
    # 清除默认段落
    p0 = cell.paragraphs[0]
    p0._p.getparent().remove(p0._p)
    for line in lines:
        p = cell.add_paragraph()
        pf = p.paragraph_format
        pf.space_before = Pt(0)
        pf.space_after = Pt(0)
        pf.line_spacing = 1.0
        run = p.add_run(line if line else " ")
        run.font.name = "Consolas"
        run.font.size = Pt(size)
        rpr = run._element.get_or_add_rPr()
        rfonts = rpr.find(qn("w:rFonts"))
        if rfonts is None:
            rfonts = OxmlElement("w:rFonts")
            rpr.append(rfonts)
        rfonts.set(qn("w:ascii"), "Consolas")
        rfonts.set(qn("w:hAnsi"), "Consolas")
        rfonts.set(qn("w:eastAsia"), "Noto Sans Mono CJK SC")
    spacer = doc.add_paragraph()
    spacer.paragraph_format.space_after = Pt(2)
    spacer.paragraph_format.line_spacing = 1.0
    _add_rich_text(spacer, "", size=2)
    return table


# ---------------------------------------------------------------- 清理模板正文，保留封面

body = doc.element.body
children = list(body.iterchildren())
for child in children[12:]:
    if child.tag == qn("w:sectPr"):
        continue
    body.remove(child)

cover = doc.paragraphs
cover_values = {
    4: "项目名称：实验室设备预约与管理系统",
    5: "学生姓名：张浩",
    6: "学　　号：250223101156",
    7: "专业班级：25级计算机科学与技术1班",
    8: "指导教师：陈艺",
    9: "完成日期：2026.12.25",
}
for idx, text in cover_values.items():
    p = cover[idx]
    if p.runs:
        p.runs[0].text = text
        for r in p.runs[1:]:
            r.text = ""
    else:
        p.add_run(text)

# ================================================================ 1 项目概述与需求分析
h1("1 项目概述与需求分析")
h2("1.1 项目背景与目标")
para("高校实验室中的示波器、开发板、投影仪等设备通常采用人工登记或群消息预约，存在时段冲突难以及时发现、"
     "逾期归还缺少约束、设备维护与预约信息割裂、信用与违规记录难以追溯等问题。为解决上述问题，本项目设计并实现"
     "《实验室设备预约与管理系统》，面向学生、教师与实验室管理员三类用户，提供从设备查询、时段预约、签到、归还到"
     "逾期扣分、设备维护与信用管理的完整闭环。")
para("项目目标包括：（1）采用控制层—业务逻辑层—数据访问层的三层架构与 C/S 通信模式，客户端为命令行交互界面，"
     "服务端基于 TCP Socket 与线程池处理并发请求；（2）运用继承、多态、接口与策略模式对用户角色、设备类型、预约规则"
     "和处罚规则建模；（3）基于 MySQL 设计满足第三范式的 6 张业务表，使用 JDBC 参数化 SQL 与事务保证数据一致性；"
     "（4）通过设备锁与数据库行锁解决并发抢约、重复归还等并发问题；（5）使用 JUnit 5 完成单元测试与集成测试，并保留"
     "真实缺陷记录与复测证据。")
para("项目边界：系统面向校内单一实验室集群，预约粒度为 30 分钟且限定在同一天开放时段内；管理员账号由初始化脚本预置；"
     "暂不包含门禁硬件联动、在线支付、跨校区调度、短信/邮件推送与图形化界面。控制层的命令行客户端可替换为桌面或 Web "
     "界面，而无需改动业务层与数据访问层。")

h2("1.2 功能需求与业务规则")
para("系统共划分 8 项核心功能（F01–F08），功能编号与后续设计、测试用例保持一致，具体需求与业务规则如表 1-1 所示。")
add_table(
    ["功能编号", "功能名称", "业务规则（输入、处理、输出）"],
    [
        ["F01", "登录与角色权限",
         "输入用户名、口令；AuthServiceImpl 查询 sys_user 并用 PBKDF2 校验口令哈希，成功生成 32 位会话令牌并返回角色、"
         "信用分与配额；失败返回 AUTH_FAILED，且不区分“用户不存在”和“口令错误”；后续请求凭 token 经 SessionManager 鉴权，"
         "管理员操作再由业务层校验角色，越权返回 FORBIDDEN。"],
        ["F02", "实验室与设备查询",
         "输入可选的实验室编号、设备类型（FIXED/PORTABLE）、状态（AVAILABLE/RETIRED）；查询实验室列表与设备列表，"
         "并按设备编号查看有效预约占用时段与维护时段；无匹配结果输出空列表提示。"],
        ["F03", "提交预约",
         "输入设备编号、开始与结束时间（yyyy-MM-dd HH:mm）。校验会话、设备可用、时间 30 分钟对齐、不早于当前、同一天且在"
         "实验室开放时段内、不超出提前天数、时长不超过 min(角色上限, 设备上限)、信用分≥门槛、有效预约数<上限、不与维护"
         "时段及有效预约重叠；成功后写入 RESERVED 并发送通知；失败按原因返回 VALIDATION_ERROR 或 CONFLICT。"],
        ["F04", "取消预约",
         "仅预约人本人、状态为 RESERVED 且当前时间早于开始时间可取消；条件更新状态为 CANCELLED 并释放时段；"
         "非本人返回 FORBIDDEN，已开始或状态不符返回 VALIDATION_ERROR / CONFLICT。"],
        ["F05", "预约查询",
         "学生/教师查询本人预约列表，管理员查询全部预约；输出预约号、预约人、设备、起止时间、状态、签到时间、归还时间，"
         "按开始时间倒序排列。"],
        ["F06", "签到与归还",
         "签到窗口为 [开始时间, 开始时间+15 分钟]，仅 RESERVED 可签到，成功后状态置 IN_USE 并记录 checked_in_at；"
         "归还仅限 IN_USE/OVERDUE，状态置 COMPLETED 并记录 returned_at；重复签到/归还由条件 UPDATE 拒绝。"],
        ["F07", "信用与处罚",
         "初始信用分 100；超过宽限期未签到（NO_SHOW）扣 10 分；逾期归还按设备费率每小时扣分（固定设备 2 分/小时、"
         "便携设备 5 分/小时，不足 1 小时按 1 小时计，单次封顶 20 分）；信用分低于 60 拒绝预约，下限为 0；"
         "每次变动写入 credit_log 流水，管理员可调整信用分并记录原因。"],
        ["F08", "设备与维护管理",
         "管理员新增/修改/启停用设备（资产编号唯一，新增默认 AVAILABLE）；登记维护时段（须 30 分钟对齐、不早于当前、"
         "不与已有维护记录或有效预约重叠）；查询用户、全部维护记录与信用流水；非管理员调用返回 FORBIDDEN。"],
    ],
    widths=[1.7, 2.8, 11.5],
    caption_text="表 1-1 功能需求与业务规则",
    font_size=8.8,
    col_align=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT],
)
para("主要业务规则归纳如下：")
bullet("**角色预约配额**：学生单次最长 4 小时、同时最多 2 个有效预约、最多提前 3 天、信用门槛 60 分；教师为 8 小时、"
       "4 个、7 天、60 分；管理员为 12 小时、10 个、30 天、门槛 0 分。")
bullet("**设备差异（多态）**：固定设备单次最长 8 小时、逾期 2 分/小时，须在实验室内使用；便携设备单次最长 12 小时、"
       "逾期 5 分/小时，可带出实验室并需按期归还。")
bullet("**预约状态机**：RESERVED → IN_USE → COMPLETED；RESERVED → CANCELLED / NO_SHOW；IN_USE → OVERDUE → COMPLETED。"
       "只有 RESERVED、IN_USE、OVERDUE 占用设备时段并计入“有效预约数”。")
bullet("**冲突判定**：区间按半开区间 [start, end) 处理，端点相接不算重叠；维护时段与有效预约均参与冲突检测。")

h2("1.3 非功能需求")
para("**易用性**：命令行客户端按角色显示不同菜单，编号选择、逐项提示输入；时间输入给出格式示例，异常信息明确指出原因"
     "与约束值（如“单次预约时长不能超过 4 小时”）；同一登录会话内主菜单只完整显示一次，减少刷屏。交互终端下口令输入"
     "使用 Console.readPassword 隐藏显示。")
para("**数据完整性**：数据库层面使用主键、唯一键、外键、ENUM 与 CHECK 约束（如 end_time > start_time、credit_score "
     "与 balance_after 位于 0–100）；应用层面通过 TransactionManager 保证“检查—写入—扣分—记流水”的原子性，"
     "状态变更使用带条件的 UPDATE 防止重复扣分与非法迁移。")
para("**异常处理**：定义 BusinessException 及其 5 个子类（参数校验、冲突、未找到、认证、权限），数据访问异常统一包装为"
     "DataAccessException；控制层 RequestRouter 将业务异常转换为包含 code/message 的失败响应，未知异常记录服务端日志并"
     "返回 INTERNAL_ERROR，不向客户端泄露堆栈。")
para("**并发与一致性**：预约、维护登记在 JVM 内按设备使用 ReentrantLock 串行，数据库事务内使用 SELECT ... FOR UPDATE "
     "锁定用户行/设备行/预约行；归还与定时任务采用条件 UPDATE 保证幂等；会话管理与设备锁使用 ConcurrentHashMap；"
     "定时调度异常全部捕获，避免单次失败终止后续任务。")
para("**网络通信**：基于 TCP 长连接的 UTF-8 行分隔 JSON 协议，一请求一响应；线程池为每个连接分配工作线程；"
     "客户端连接超时 5 秒并在服务端断开时给出友好提示；会话令牌随机生成且退出登录即失效。")
para("**安全与可维护性**：口令使用 PBKDF2WithHmacSHA256（120000 次迭代、16 字节随机盐、256 位密钥）存储；所有 SQL "
     "使用 PreparedStatement 参数化；不在日志中输出口令；数据库连接信息仅含本地演示账号并支持环境变量覆盖；分层清晰、"
     "依赖通过构造方法注入（如 AppContext），时钟 Clock 可注入以便测试。")

# ================================================================ 2 系统总体设计
h1("2 系统总体设计")
h2("2.1 系统架构")
para("系统采用控制层—业务逻辑层—数据访问层的三层架构，并进一步将控制层划分为客户端与服务端两部分，二者通过 TCP "
     "Socket 通信。总体架构如图 2-1 所示。")
figure(DIAGRAMS / "arch.png", "图 2-1 系统总体架构图")
para("**控制层（客户端）**由 ClientMain、ConsoleClient 与 ServerConnection 组成：ClientMain 解析主机与端口并建立连接；"
     "ConsoleClient 负责登录、按角色展示菜单、收集输入并格式化输出；ServerConnection 封装 Socket 读写，把请求序列化为"
     "单行 JSON 并解析响应。")
para("**控制层（服务端）**由 LabServer、ClientHandler、RequestRouter、SessionManager 与定时调度组成：LabServer 持有"
     " ServerSocket 与固定大小线程池（默认 8 个线程），accept 循环将每个客户端连接提交为一个 ClientHandler 任务；"
     "ClientHandler 按 UTF-8 行读取 JSON 请求并写回响应；RequestRouter 完成 action 分发、会话鉴权、参数解析、"
     "调用业务层并把结果映射为统一 Response；SessionManager 以 ConcurrentHashMap 保存 token 与会话快照；"
     "ScheduledExecutorService 每 30 秒触发一次 ReservationTaskService.processDueTasks()。")
para("**业务逻辑层（Service）**包含 AuthService、EquipmentService、ReservationService、AdminService 与 "
     "ReservationTaskService 五个接口及实现。业务层通过 ReservationPolicy 与 PenaltyPolicy 两个策略接口封装预约规则和"
     "信用处罚规则，通过 NotificationSender 解耦通知输出，通过 EquipmentLockManager 管理设备级 ReentrantLock，"
     "并通过 TransactionManager 划定事务边界。业务对象（User、Equipment、Reservation 等）及其继承体系位于 domain 包，"
     "由各层共享。")
para("**数据访问层（DAO）**包含 6 个 DAO 接口与对应 Jdbc*DaoImpl 实现、DaoFactory、DBUtil、TransactionManager。"
     "DBUtil 从 db.properties（可被环境变量覆盖）读取连接参数并加载驱动；TransactionManager 在同一连接上执行一组 DAO "
     "操作，正常提交、异常回滚，并把 SQLException 包装为 DataAccessException；DaoFactory 绑定当前事务连接并按需创建各表"
     "DAO。调用关系为：客户端 → 协议 → ClientHandler → RequestRouter → Service → TransactionManager/DaoFactory → "
     "Jdbc*DaoImpl → MySQL；依赖方向自上而下，控制层不直接访问 DAO。")

h2("2.2 功能模块划分")
para("按照业务职责将系统划分为 8 个模块，模块与需求、职责及主要类的对应关系如表 2-1 所示，与图 2-1 的分层结构保持一致。")
add_table(
    ["模块名称", "对应需求", "模块职责", "主要类或包"],
    [
        ["用户认证模块", "F01", "登录校验、PBKDF2 口令校验、会话令牌签发与注销、请求鉴权",
         "AuthServiceImpl、SessionManager、PasswordUtil、RequestRouter"],
        ["设备查询模块", "F02", "实验室列表、设备按条件筛选、设备占用时段与维护时段查询",
         "EquipmentServiceImpl、LabDao、EquipmentDao、ReservationDao、MaintenanceDao"],
        ["预约业务模块", "F03–F06", "预约、取消、签到、归还、我的预约与状态机控制，并发控制与事务",
         "ReservationServiceImpl、Reservation、EquipmentLockManager"],
        ["信用处罚模块", "F07", "未签到与逾期扣分、信用准入校验、信用流水记录与管理员调整",
         "DefaultPenaltyPolicy、ReservationTaskServiceImpl、UserDao、CreditLogDao"],
        ["管理员模块", "F08", "设备新增/修改/启停用、维护时段登记与冲突检测、用户与信用管理",
         "AdminServiceImpl、AdminService"],
        ["网络与协议模块", "全部", "Socket 监听、线程池分发、JSON 请求响应编解码、错误码统一映射",
         "LabServer、ClientHandler、RequestRouter、protocol.*"],
        ["定时任务模块", "F06、F07", "周期扫描超时未签到与逾期预约，幂等更新状态并发送通知",
         "ReservationTaskServiceImpl、LabServer（ScheduledExecutorService）"],
        ["基础设施模块", "全部", "事务模板、DAO 工厂、连接配置、依赖装配、异常层次与时间/口令工具",
         "TransactionManager、DaoFactory、DBUtil、AppContext、exception.*、util.*"],
    ],
    widths=[2.4, 1.9, 6.0, 5.7],
    caption_text="表 2-1 功能模块划分",
    font_size=8.8,
    col_align=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT],
)

h2("2.3 项目包结构")
para("项目采用 Maven 标准目录结构，主代码位于 src/main/java/edu/cjsy/labres，按“控制层—业务层—数据访问层—领域模型—"
     "基础设施”组织包，测试代码位于 src/test/java 下与之对应的包中。目录树如下：")
code_block("""final_proj/
├── pom.xml                              # Maven 构建与依赖配置
├── README.md                            # 环境、启动步骤与项目说明
├── sql/  init.sql / schema.sql / sample_data.sql
├── scripts/  init-db.sh / run-server.sh / run-client.sh
├── src/main/java/edu/cjsy/labres/
│   ├── config/      AppContext.java（手工依赖装配）
│   ├── domain/      User, Student, Teacher, Admin, UserFactory,
│   │                Equipment, FixedEquipment, PortableEquipment, EquipmentFactory,
│   │                Reservation, Lab, MaintenanceRecord, CreditLog, 4 个枚举
│   ├── exception/   BusinessException 及 Validation/Conflict/NotFound/Auth/Permission/DataAccess
│   ├── util/        PasswordUtil, TimeUtil, AppConfig
│   ├── dao/         UserDao, LabDao, EquipmentDao, ReservationDao, MaintenanceDao,
│   │                CreditLogDao, DaoFactory, DBUtil, TransactionManager
│   │   └── impl/    JdbcUserDao, JdbcLabDao, JdbcEquipmentDao, JdbcReservationDao,
│   │                JdbcMaintenanceDao, JdbcCreditLogDao
│   ├── service/     AuthService, EquipmentService, ReservationService, AdminService,
│   │   │            ReservationTaskService, dto/ReturnResult, dto/TaskSummary
│   │   ├── impl/    Auth/Equipment/Reservation/Admin/ReservationTaskServiceImpl
│   │   ├── policy/  ReservationPolicy, DefaultReservationPolicy, ReservationContext,
│   │   │            PenaltyPolicy, DefaultPenaltyPolicy
│   │   ├── notify/  NotificationSender, ConsoleNotificationSender, NoopNotificationSender
│   │   └── support/ EquipmentLockManager
│   ├── protocol/    Request, Response, JsonUtil（行分隔 JSON 协议）
│   ├── server/      LabServer, ClientHandler, RequestRouter, SessionManager,
│   │                ResponseMapper, ServerMain
│   └── client/      ClientMain, ConsoleClient, ServerConnection
├── src/main/resources/  app.properties, db.properties
├── src/test/java/edu/cjsy/labres/
│   ├── domain/      DomainModelTest, ReservationTest
│   ├── util/        PasswordUtilTest, TimeUtilTest
│   ├── service/policy/  DefaultReservationPolicyTest, DefaultPenaltyPolicyTest
│   ├── dao/         DaoIntegrationTest
│   ├── service/     ReservationServiceIntegrationTest, AdminServiceIntegrationTest,
│   │                SchedulerIntegrationTest, ConcurrencyIntegrationTest
│   ├── server/      SocketServerIntegrationTest
│   └── support/     TestDatabase, TestFixture, TestContexts
└── docs/            diagrams/（图表源码与 PNG）, screenshots/, evidence/, dev-log.md""", size=8.2)
para("说明：domain 包只依赖 util 与 exception，不含任何 JDBC 代码；dao 包只负责 SQL 与结果集映射；service 包通过接口与"
     "策略组织业务规则，不感知 Socket 与协议细节；server 与 client 构成控制层，仅通过 Service 接口与 protocol 包交互。"
     "测试代码中 support 包提供测试库重建（TestDatabase）、夹具（TestFixture）与可注入固定时钟的上下文（TestContexts），"
     "各集成测试类按被测层次一一对应。")

h2("2.4 关键业务流程")
para("选取核心业务“提交预约”绘制业务流程图（图 2-2）和“预约—签到—归还”时序图（图 2-3），标出正常路径、校验条件与"
     "异常分支。")
figure(DIAGRAMS / "flow_reserve.png", "图 2-2 提交预约核心业务流程图", max_width=15.5)
para("预约流程中，请求先经会话校验；通过后获取设备级锁并开启数据库事务，锁定用户行与设备行，加载配额、信用分、"
     "有效预约数、冲突预约与维护记录，随后由 ReservationPolicy 依次校验设备状态、时间合法性、时长、信用与数量配额、"
     "维护与预约冲突。任一校验失败都会回滚事务、释放锁，并返回带错误码的失败响应（VALIDATION_ERROR 或 CONFLICT）；"
     "全部通过后插入 RESERVED 预约、提交事务并在锁外输出通知。")
figure(DIAGRAMS / "sequence.png", "图 2-3 预约—签到—归还时序图", max_width=14.2)
para("时序图展示了三类核心操作与定时任务的协作：提交预约通过 ReentrantLock 与 SELECT ... FOR UPDATE 串行校验；"
     "签到在事务内锁定预约行并校验时间窗口后以条件 UPDATE 置为 IN_USE；归还时锁定预约行与用户行，计算逾期分钟数和"
     "扣分，更新预约状态、信用分并写入信用流水；定时任务每 30 秒扫描超时未签到与逾期未还预约，以独立事务逐条处理，"
     "条件 UPDATE 保证重复执行不重复扣分。")

# ================================================================ 3 数据库设计与实现
h1("3 数据库设计与实现")
h2("3.1 概念结构设计")
para("数据库名为 labres（测试库为 labres_test），字符集 utf8mb4。概念模型包含 6 个实体：用户（sys_user）、实验室（lab）、"
     "设备（equipment）、预约（reservation）、维护记录（maintenance_record）与信用流水（credit_log）。实体及联系如"
     "图 3-1 所示。")
figure(DIAGRAMS / "er.png", "图 3-1 数据库 E-R 图", max_width=13.6)
para("主要联系与基数：一个实验室包含多台设备（1:N）；一名用户可提交多条预约（1:N）；一台设备可被预约多次（1:N）；"
     "一台设备可有多条维护记录（1:N），维护记录由管理员用户登记（1:N）；一名用户可产生多条信用流水（1:N）；"
     "一条预约可关联多条信用流水（0..1:N，管理员手工调整时流水不关联预约）。")

h2("3.2 逻辑结构与数据表设计")
para("逻辑结构共 6 张表，通过外键建立引用完整性：equipment.lab_id → lab.lab_id，reservation.user_id → sys_user.user_id，"
     "reservation.equipment_id → equipment.equipment_id，maintenance_record.equipment_id → equipment.equipment_id，"
     "maintenance_record.admin_id → sys_user.user_id，credit_log.user_id → sys_user.user_id，credit_log.reservation_id → "
     "reservation.reservation_id（可空）。各表结构如下。")

FIELD_HEADERS = ["字段名", "数据类型/长度", "主键/外键", "非空/唯一等约束", "字段含义"]
FIELD_WIDTHS = [2.9, 4.0, 2.2, 3.7, 3.2]


def field_table(caption_text, fields):
    add_table(FIELD_HEADERS, fields, widths=FIELD_WIDTHS, caption_text=caption_text, font_size=8.6, header_size=8.8,
              col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER,
                         WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT])


field_table("表 3-1 sys_user（系统用户表）", [
    ["user_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "用户编号"],
    ["username", "VARCHAR(32)", "无", "非空、唯一（uk_user_username）", "登录名"],
    ["password_hash", "VARCHAR(255)", "无", "非空", "PBKDF2 加盐哈希（pbkdf2$迭代$盐$密钥）"],
    ["real_name", "VARCHAR(32)", "无", "非空", "真实姓名"],
    ["department", "VARCHAR(64)", "无", "可空", "院系 / 班级"],
    ["role", "ENUM('STUDENT','TEACHER','ADMIN')", "无", "非空", "用户角色"],
    ["credit_score", "INT", "无", "非空、默认 100、CHECK 0–100", "当前信用分"],
    ["created_at", "DATETIME", "无", "非空、默认 CURRENT_TIMESTAMP", "创建时间"],
])
para("用途：保存三类角色的登录凭据、角色与信用分；角色决定 Java 子类类型，信用分用于预约准入与扣分，created_at 记录建档时间。")

field_table("表 3-2 lab（实验室表）", [
    ["lab_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "实验室编号"],
    ["name", "VARCHAR(64)", "无", "非空", "实验室名称"],
    ["building", "VARCHAR(64)", "无", "非空、与 room_no 联合唯一", "所在楼栋"],
    ["room_no", "VARCHAR(16)", "无", "非空、与 building 联合唯一", "房间号"],
    ["open_time", "TIME", "无", "非空、CHECK open_time < close_time", "开放开始时间"],
    ["close_time", "TIME", "无", "非空、CHECK open_time < close_time", "开放结束时间"],
])
para("用途：定义实验室位置与每日开放时段；预约时间必须落在所属实验室开放区间内。")

field_table("表 3-3 equipment（设备表）", [
    ["equipment_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "设备编号"],
    ["asset_code", "VARCHAR(32)", "无", "非空、唯一（uk_equipment_asset）", "资产编号"],
    ["name", "VARCHAR(64)", "无", "非空", "设备名称"],
    ["category", "VARCHAR(32)", "无", "非空", "设备类别"],
    ["equipment_type", "ENUM('FIXED','PORTABLE')", "无", "非空", "设备类型（映射为 Java 子类）"],
    ["lab_id", "BIGINT", "FK→lab.lab_id", "非空、普通索引 idx_equipment_lab", "所属实验室"],
    ["status", "ENUM('AVAILABLE','RETIRED')", "无", "非空、默认 AVAILABLE", "设备状态"],
    ["created_at", "DATETIME", "无", "非空、默认 CURRENT_TIMESTAMP", "创建时间"],
])
para("用途：保存设备基础信息、所属实验室、类型与启停用状态；类型 FIXED/PORTABLE 由 EquipmentFactory 还原为 "
     "FixedEquipment 或 PortableEquipment 实体。")

field_table("表 3-4 reservation（预约表）", [
    ["reservation_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "预约编号"],
    ["user_id", "BIGINT", "FK→sys_user.user_id", "非空、索引 idx_reservation_user", "预约人"],
    ["equipment_id", "BIGINT", "FK→equipment.equipment_id", "非空、与时间组成联合索引", "预约设备"],
    ["start_time", "DATETIME", "无", "非空", "预约开始时间"],
    ["end_time", "DATETIME", "无", "非空、CHECK end_time > start_time", "预约结束时间"],
    ["status", "ENUM('RESERVED','IN_USE','OVERDUE','COMPLETED','CANCELLED','NO_SHOW')", "无", "非空、默认 RESERVED、索引",
     "预约状态"],
    ["checked_in_at", "DATETIME", "无", "可空", "签到时间"],
    ["returned_at", "DATETIME", "无", "可空", "归还 / 释放时间"],
    ["created_at", "DATETIME", "无", "非空、默认 CURRENT_TIMESTAMP", "创建时间"],
])
para("用途：记录预约的时段、状态与签到/归还时间；联合索引 (equipment_id, start_time, end_time) 支持冲突查询，"
     "(equipment_id, start_time, end_time) 与 status 索引用于定时任务候选扫描。")

field_table("表 3-5 maintenance_record（设备维护记录表）", [
    ["maintenance_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "维护编号"],
    ["equipment_id", "BIGINT", "FK→equipment.equipment_id", "非空、与时间组成联合索引", "维护设备"],
    ["admin_id", "BIGINT", "FK→sys_user.user_id", "非空", "登记管理员"],
    ["start_time", "DATETIME", "无", "非空", "维护开始时间"],
    ["end_time", "DATETIME", "无", "非空、CHECK end_time > start_time", "维护结束时间"],
    ["reason", "VARCHAR(200)", "无", "非空", "维护原因"],
    ["created_at", "DATETIME", "无", "非空、默认 CURRENT_TIMESTAMP", "创建时间"],
])
para("用途：登记设备不可用时段，预约校验与维护登记均会检查与其时段是否重叠。")

field_table("表 3-6 credit_log（信用分变动流水表）", [
    ["log_id", "BIGINT", "PK", "非空、AUTO_INCREMENT", "流水编号"],
    ["user_id", "BIGINT", "FK→sys_user.user_id", "非空、普通索引 idx_credit_user", "用户"],
    ["reservation_id", "BIGINT", "FK→reservation.reservation_id", "可空（管理员调整时为空）", "关联预约"],
    ["delta", "INT", "无", "非空", "本次变动值（正数加分、负数扣分）"],
    ["balance_after", "INT", "无", "非空、CHECK 0–100", "变动后余额"],
    ["reason", "VARCHAR(200)", "无", "非空", "变动原因"],
    ["created_at", "DATETIME", "无", "非空、默认 CURRENT_TIMESTAMP", "创建时间"],
])
para("用途：审计每次信用分变化的来源与结果，支持按用户倒序查询与管理员追溯；reservation_id 可空用于记录管理员手工调整。")

para("**第三范式（3NF）说明**：六张表均以单一自增列作为主键，不存在复合主键，因此非主属性对主键不存在部分函数依赖。"
     "各表非主属性之间也不存在传递依赖：设备所属实验室的名称、位置、开放时段单独存放于 lab 表，equipment 仅保存 lab_id；"
     "预约不冗余保存设备名称与用户姓名，列表查询通过 JOIN 实时获取；维护记录不保存设备名与管理员名，仅通过外键引用；"
     "信用流水只保存本次变动值与变动后余额作为不可变历史快照，当前余额维护在 sys_user.credit_score 中，二者在同一事务中"
     "同步更新，属于为查询与准入校验性能而保留的受控冗余，并非 3NF 违例。各表均满足第三范式。")
para("初始化与样例数据：`sql/schema.sql` 定义上述表结构与约束（含删除旧表语句，供测试重建）；`sql/sample_data.sql` 提供"
     "6 个虚构账号、3 个实验室、8 台设备、3 条预约、1 条维护记录与 1 条信用流水，全部为虚构数据，口令为 PBKDF2 哈希；"
     "`sql/init.sql` 负责创建 labres / labres_test 数据库与本地演示账号 labres/labres123 并依次导入脚本。")

h2("3.3 JDBC 数据访问设计")
para("系统使用 mysql-connector-j 26.10.0 驱动，URL 启用 useUnicode/characterEncoding=utf8、useSSL=false 与"
     " connectionTimeZone=Asia/Shanghai，确保数据库会话时区与应用一致。DBUtil 在类加载时读取 classpath 根目录的"
     " db.properties（支持 LABRES_DB_URL / LABRES_DB_USER / LABRES_DB_PASSWORD 环境变量覆盖）并加载驱动，"
     "getConnection() 每次返回新连接，由调用方使用 try-with-resources 自动关闭，避免连接泄漏。")
para("事务处理由 TransactionManager 统一封装：execute(SqlFunction<T>) 获取连接、关闭自动提交，在回调中通过 DaoFactory "
     "获取各表 DAO 并在同一连接上执行操作；正常结束提交，出现 SQLException 或运行时异常则回滚，SQLException 统一包装为"
     " DataAccessException 向上抛出。事务边界位于业务层（如 ReservationServiceImpl.reserve / finish、"
     "AdminServiceImpl.addMaintenance / adjustCredit），DAO 只负责单条 SQL。所有 SQL 均使用 PreparedStatement 占位符"
     "传参，不使用字符串拼接用户输入；对并发敏感的读取使用 SELECT ... FOR UPDATE，状态更新使用带 WHERE 条件的 UPDATE "
     "并依据影响行数判断是否成功（CAS）。实际实现的增删改查操作如表 3-7 所示。")
add_table(
    ["操作类型", "操作对象", "DAO 类和方法", "关键 SQL 或处理说明"],
    [
        ["新增", "用户", "JdbcUserDao.insert(user, passwordHash)", "INSERT INTO sys_user(...)；返回自增主键"],
        ["查询", "用户", "JdbcUserDao.findByUsername / findById / findAll",
         "参数化 SELECT；按 role 经 UserFactory 还原 Student/Teacher/Admin"],
        ["锁定 / 修改", "用户", "JdbcUserDao.lockById / updateCreditScore",
         "SELECT ... FOR UPDATE 锁定用户行；UPDATE sys_user SET credit_score=? WHERE user_id=?"],
        ["查询 / 新增", "实验室", "JdbcLabDao.findById / findAll / insert", "SELECT / INSERT lab；TIME 映射为 LocalTime"],
        ["新增 / 修改", "设备", "JdbcEquipmentDao.insert / update / updateStatus",
         "INSERT / UPDATE equipment；按 equipment_type 经 EquipmentFactory 还原子类"],
        ["查询 / 锁定", "设备", "JdbcEquipmentDao.findById / lockById / findByAssetCode / search",
         "联表 lab 带出 lab_name；lockById 使用 FOR UPDATE；search 动态拼接 WHERE 占位符并绑定参数"],
        ["新增", "预约", "JdbcReservationDao.insert",
         "INSERT reservation(user_id, equipment_id, start_time, end_time, status, ..., created_at)；状态 RESERVED"],
        ["查询", "预约", "JdbcReservationDao.findById / findByIdForUpdate / findBlockingByEquipment / findByUser / findAll / countActiveByUser",
         "联表 sys_user、equipment 带出姓名/设备名/资产编号；有效状态过滤 RESERVED/IN_USE/OVERDUE；FOR UPDATE 锁预约行"],
        ["状态更新", "预约", "JdbcReservationDao.updateStatus / checkIn / finish",
         "UPDATE reservation SET status=? WHERE reservation_id=? AND status=?；checkIn 与 finish 使用状态集合条件，返回影响行数"],
        ["候选查询", "预约", "JdbcReservationDao.findNoShowCandidates / findOverdueCandidates",
         "start_time < now-宽限期 且状态 RESERVED；end_time < now 且状态 IN_USE"],
        ["新增 / 查询", "维护记录", "JdbcMaintenanceDao.insert / findById / findByEquipment / findAll",
         "INSERT / SELECT maintenance_record，联表带出设备名称与管理员姓名"],
        ["新增 / 查询", "信用流水", "JdbcCreditLogDao.insert / findByUser",
         "INSERT credit_log（reservation_id 可空，使用 setNull）；按 log_id 倒序查询并联表用户姓名"],
    ],
    widths=[1.6, 1.9, 6.0, 6.5],
    caption_text="表 3-7 JDBC 增删改查操作与方法",
    font_size=8.2,
    col_align=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT],
)

# ================================================================ 4 面向对象详细设计
h1("4 面向对象详细设计")
h2("4.1 业务对象与类图")
para("领域模型类图如图 4-1 所示，包含用户继承体系（User → Student/Teacher/Admin）、设备继承体系（Equipment → "
     "FixedEquipment/PortableEquipment）、预约实体 Reservation 及其状态迁移方法，以及 Lab、MaintenanceRecord、"
     "CreditLog 等实体与 4 个枚举。所有实体属性私有，状态变更通过实体方法校验后执行。")
figure(DIAGRAMS / "class_domain.png", "图 4-1 系统主要类图（领域模型）", max_width=16.0)
para("业务层、策略接口与依赖关系如图 4-2 所示：五个 Service 接口分别由对应实现类实现；ReservationPolicy 与"
     " PenaltyPolicy 为策略接口，DefaultReservationPolicy 与 DefaultPenaltyPolicy 为默认实现；NotificationSender "
     "有控制台与空实现两种；各服务通过构造方法注入 TransactionManager、EquipmentLockManager、策略、通知器与 Clock，"
     "由 AppContext 集中装配。")
figure(DIAGRAMS / "class_service.png", "图 4-2 业务层与策略接口类图", max_width=15.5)
para("数据访问层类图如图 4-3 所示：6 个 DAO 接口由 6 个 Jdbc*DaoImpl 实现，DaoFactory 持有事务连接并按需返回 DAO "
     "实例，TransactionManager 通过 DBUtil 获取连接并绑定 DaoFactory，保证同一事务内所有 DAO 共享同一连接。")
figure(DIAGRAMS / "class_dao.png", "图 4-3 数据访问层类图", max_width=15.5)

h2("4.2 主要类及职责")
para("主要类的核心属性、主要方法与职责如表 4-1 所示，体现属性封装、行为内聚与职责单一原则。")
add_table(
    ["类名", "主要属性及类型", "主要方法", "类职责"],
    [
        ["User（抽象类）",
         "id:Long、username:String、passwordHash:String、realName:String、department:String、creditScore:int",
         "role()、maxReservationHours()、maxActiveReservations()、maxAdvanceDays()、minCreditToReserve()、applyCreditDelta(int)、canReserveByCredit()",
         "封装用户共性；以抽象方法声明角色差异配额，供策略层多态调用；信用分调整限制在 0–100"],
        ["Student / Teacher / Admin",
         "继承 User，无新增属性",
         "重写 role() 与四个配额方法",
         "分别实现学生（4h/2 个/3 天）、教师（8h/4 个/7 天）、管理员（12h/10 个/30 天、门槛 0）规则"],
        ["Equipment（抽象类）",
         "id:Long、assetCode:String、name:String、category:String、labId:Long、status:EquipmentStatus、labName:String",
         "type()、maxReservationHours()、overduePenaltyPerHour()、usageTip()、isAvailable()、changeStatus(EquipmentStatus)",
         "封装设备共性；通过抽象方法多态定义设备类型差异；状态变更受校验"],
        ["FixedEquipment / PortableEquipment",
         "继承 Equipment",
         "重写 type()、maxReservationHours()、overduePenaltyPerHour()、usageTip()",
         "固定设备 8 小时、2 分/小时、实验室内使用；便携设备 12 小时、5 分/小时、可带出并须归还"],
        ["Reservation",
         "id:Long、userId:Long、equipmentId:Long、startTime/endTime/checkedInAt/returnedAt/createdAt:LocalDateTime、status:ReservationStatus",
         "create()、checkIn(now, graceMinutes)、cancel(now)、finish(now)、markNoShow()、markOverdue()、overdueMinutes(now)、overlaps()、isBlocking()、isOwnedBy()",
         "预约实体与状态机；所有状态迁移校验与时间计算内聚于实体，非法迁移抛出 ConflictException/ValidationException"],
        ["Lab",
         "id:Long、name:String、building:String、roomNo:String、openTime/closeTime:LocalTime",
         "openAt(LocalDate)、closeAt(LocalDate)、getLocation()",
         "实验室信息与开放时段计算，供预约策略判断是否在开放时间内"],
        ["MaintenanceRecord / CreditLog",
         "维护：id、equipmentId、adminId、startTime、endTime、reason；流水：id、userId、reservationId、delta、balanceAfter、reason",
         "overlaps(start, end)、getter 与展示字段填充方法",
         "维护时段实体（供冲突检测）与不可变信用流水（供审计查询）"],
        ["ReservationServiceImpl",
         "txManager、reservationPolicy、penaltyPolicy、lockManager、notifier、clock、graceMinutes",
         "reserve、cancel、checkIn、finish、listMine、listAll",
         "预约核心业务：设备锁与事务、规则校验、状态迁移、逾期结算、信用扣分与通知"],
        ["AdminServiceImpl",
         "txManager、lockManager、clock",
         "addEquipment、updateEquipment、setEquipmentStatus、addMaintenance、adjustCredit、listUsers、listCreditLogs、listAllMaintenance",
         "管理员业务：权限校验、设备维护、维护时段冲突检测、信用调整与流水"],
        ["ReservationTaskServiceImpl",
         "txManager、penaltyPolicy、notifier、clock、graceMinutes",
         "processDueTasks()、processNoShows(now)、markOverdue(now)",
         "定时处理未签到与逾期预约；逐条独立事务、条件更新保证幂等，异常逐条记录日志"],
        ["DefaultReservationPolicy / DefaultPenaltyPolicy",
         "无状态策略对象",
         "validate(ReservationContext)；noShowPenalty()、overduePenalty(Equipment, long)",
         "集中预约规则与信用处罚规则，实现策略接口，便于替换扩展与单元测试"],
        ["Jdbc*DaoImpl（6 个）",
         "connection:Connection",
         "insert、findById、lockById、search、updateStatus、checkIn、finish、countActiveByUser 等",
         "封装 PreparedStatement、结果集映射与多态实体还原，只关注单条 SQL 与数据映射"],
    ],
    widths=[3.0, 4.6, 4.4, 4.0],
    caption_text="表 4-1 主要类及职责",
    font_size=8.0,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT],
)

h2("4.3 继承与多态设计")
para("系统在用户、设备与异常三处使用继承，并配合抽象类、工厂与多态调用消除角色和类型的 if/else 判断，具体如表 4-2 所示。")
add_table(
    ["父类/子类", "共享或重写方法", "设计理由及使用场景"],
    [
        ["User → Student / Teacher / Admin",
         "共享 id、username、passwordHash、realName、department、creditScore 及 applyCreditDelta、canReserveByCredit；"
         "重写 role()、maxReservationHours()、maxActiveReservations()、maxAdvanceDays()、minCreditToReserve()",
         "三类用户的共有属性与信用逻辑一致，放入抽象父类；配额差异由子类实现。调用点：DefaultReservationPolicy.validate() "
         "通过 User 引用调用 maxReservationHours()、maxAdvanceDays()、minCreditToReserve()；ResponseMapper.userMap() "
         "调用 role()；UserFactory 按数据库 role 字段还原具体子类（domain/User*.java）。"],
        ["Equipment → FixedEquipment / PortableEquipment",
         "共享 id、assetCode、name、category、labId、status 及 isAvailable、changeStatus；重写 type()、"
         "maxReservationHours()、overduePenaltyPerHour()、usageTip()",
         "固定设备与便携设备的时长、逾期费率、提示语不同，用多态替代类型判断。调用点：DefaultReservationPolicy 中 "
         "min(user.maxReservationHours(), equipment.maxReservationHours())；DefaultPenaltyPolicy.overduePenalty() "
         "调用 equipment.overduePenaltyPerHour()；ResponseMapper.equipmentMap() 调用 type()/usageTip()（domain/Equipment*.java）。"],
        ["BusinessException → ValidationException / ConflictException / NotFoundException / AuthException / PermissionException",
         "共享 code、message 字段与 getCode()；各子类在构造中固定错误码",
         "统一失败响应模型，RequestRouter.handle() 捕获 BusinessException 后直接以 code/message 返回客户端，"
         "区分参数规则错误、状态冲突、资源不存在、认证失败与越权（exception/*.java）。"],
        ["接口 → 实现类（Service/DAO/策略/通知）",
         "共享方法签名，具体实现由 AppContext 装配",
         "面向接口编程降低耦合；如 ReservationServiceImpl 依赖 ReservationPolicy 与 PenaltyPolicy 接口，"
         "测试可用固定 Clock 与 NoopNotificationSender 替换协作对象（service/**、dao/**）。"],
    ],
    widths=[3.1, 5.1, 7.8],
    caption_text="表 4-2 继承与多态设计",
    font_size=8.3,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT],
)
para("继承合理性说明：父类均表示“is-a”关系（学生是用户、便携投影仪是设备），共享状态与模板行为放在父类，差异行为由"
     "子类以常量实现抽象方法；不使用继承表达“角色权限组合”等变化维度。多态带来的直接收益是：新增设备类型只需增加"
     "Equipment 子类并在 EquipmentFactory 中注册，预约时长、逾期费率和展示逻辑自动适配，无需修改策略与服务层代码。")

h2("4.4 接口设计与实现")
para("系统中的主要接口、关键方法、实现类与调用方如表 4-3 所示。接口用于隔离规则策略、通知方式、业务契约与数据访问细节，"
     "配合 AppContext 的构造注入实现可替换与可测试。")
add_table(
    ["接口名", "关键方法", "实现类", "调用方及作用"],
    [
        ["ReservationPolicy", "validate(ReservationContext)",
         "DefaultReservationPolicy",
         "ReservationServiceImpl.reserve() 调用；集中预约合法性规则，新增规则时可替换实现而不改业务主流程"],
        ["PenaltyPolicy", "noShowPenalty(); overduePenalty(Equipment, long)",
         "DefaultPenaltyPolicy",
         "ReservationServiceImpl.finish() 与 ReservationTaskServiceImpl 调用；封装未签到与差异化逾期扣分及封顶逻辑"],
        ["NotificationSender", "send(recipient, title, content)",
         "ConsoleNotificationSender、NoopNotificationSender",
         "预约、取消、逾期扣分后由业务层调用；控制台实现输出服务端通知，测试与单元场景使用空实现"],
        ["AuthService / EquipmentService / ReservationService / AdminService / ReservationTaskService",
         "见 4.1 类图（login、search、reserve、finish、addMaintenance、processDueTasks 等）",
         "对应 *ServiceImpl",
         "RequestRouter 通过接口调用业务层；控制层不依赖实现类，便于替换与分层测试"],
        ["UserDao / LabDao / EquipmentDao / ReservationDao / MaintenanceDao / CreditLogDao",
         "findByUsername、lockById、search、insert、findByIdForUpdate、updateStatus、checkIn、finish 等",
         "JdbcUserDao、JdbcLabDao、JdbcEquipmentDao、JdbcReservationDao、JdbcMaintenanceDao、JdbcCreditLogDao",
         "Service 层经 DaoFactory 获取；封装 SQL 与映射，测试也可针对接口替换实现"],
        ["TransactionManager.SqlFunction<T>（函数式接口）",
         "T apply(Connection connection) throws SQLException",
         "由业务层以 lambda 传入",
         "TransactionManager.execute() 的回调契约，统一事务提交/回滚与连接关闭"],
    ],
    widths=[3.4, 4.4, 3.4, 4.8],
    caption_text="表 4-3 接口设计与实现",
    font_size=8.2,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT],
)

# ================================================================ 5 系统实现与运行效果
h1("5 系统实现与运行效果")
h2("5.1 开发环境及运行方式")
para("项目实际使用的开发与运行环境如表 5-1 所示。")
add_table(
    ["项目", "实际使用的版本或配置"],
    [
        ["操作系统", "Linux（Fedora），Bash 终端"],
        ["JDK 与编译", "本机 OpenJDK 25 运行时 / OpenJDK 27 javac 编译；Maven 参数 release=17（源码兼容 JDK 17+）"],
        ["构建工具", "Apache Maven 3.9.9；maven-compiler-plugin 3.16.0、maven-surefire-plugin 3.7.0、maven-shade-plugin 3.6.2"],
        ["数据库", "Docker 容器 java-JDBC，MySQL 26.10.0（MySQL 8+ 语法），主机端口 3306；数据库 labres（演示）与 labres_test（测试），utf8mb4"],
        ["JDBC 驱动", "com.mysql:mysql-connector-j:26.10.0；URL 配置 serverTimezone/connectionTimeZone=Asia/Shanghai"],
        ["第三方依赖", "Gson 2.15.0（JSON 协议，Apache-2.0）；JUnit Jupiter 5.14.5（测试，EPL-2.0）"],
        ["程序入口与启动方式", "服务端 edu.cjsy.labres.server.ServerMain（默认端口 9527）；客户端 edu.cjsy.labres.client.ClientMain；"
                           "打包产物 target/lab-reservation.jar，可执行 scripts/run-server.sh 与 scripts/run-client.sh"],
        ["配置文件", "src/main/resources/app.properties（服务端口、线程池大小 8、签到宽限 15 分钟、定时任务间隔 30 秒、通知开关）；"
                  "db.properties（支持 LABRES_DB_URL / LABRES_DB_USER / LABRES_DB_PASSWORD 环境变量覆盖）"],
        ["文档与图表工具", "PlantUML 1.2026.10 + Graphviz dot；Python 3.13（python-docx、Pillow，仅用于生成报告与渲染截图，非运行依赖）"],
    ],
    widths=[3.8, 12.2],
    caption_text="表 5-1 开发环境与运行配置",
    font_size=8.8,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT],
)
para("可复现的启动步骤如下（在项目根目录执行，MySQL 管理员口令仅作为脚本参数，不在源码中硬编码为真实凭据）：")
para("（1）启动 Docker 中的 MySQL 容器：`docker start java-JDBC`（或确认容器已运行），确认 3306 端口可连接；", indent=False)
para("（2）初始化数据库：执行 `./scripts/init-db.sh`，脚本调用 mysql 客户端执行 sql/init.sql，创建 labres、labres_test、"
     "演示账号 labres/labres123，并导入表结构与样例数据；如 root 口令不同，可通过环境变量 MYSQL_ROOT_PASSWORD 覆盖；", indent=False)
para("（3）运行全量测试：`mvn clean test`，测试会自动重建 labres_test 中的表（见 src/test/resources/db.properties）；", indent=False)
para("（4）构建可执行包：`mvn clean package`，生成 target/lab-reservation.jar（Shade 打包，内含 MySQL 驱动与 Gson）；", indent=False)
para("（5）启动服务端：终端 1 执行 `./scripts/run-server.sh`（可加端口参数，或设置 LABRES_SERVER_PORT）；看到“服务端已启动，"
     "监听端口 9527”后即可；", indent=False)
para("（6）启动客户端：终端 2 执行 `./scripts/run-client.sh`，使用样例账号（如学生 student01/123456、管理员 admin/admin123）"
     "登录并按菜单操作；服务端控制台会输出预约成功、逾期等通知。", indent=False)

h2("5.2 核心功能实现")
para("下面按功能编号选取关键实现片段进行说明（完整代码见 src/main/java/edu/cjsy/labres 下对应文件，此处不整篇粘贴源码）。")
h3("（1）F01 登录认证与口令校验")
para("文件：`service/impl/AuthServiceImpl.java` 的 login()；`util/PasswordUtil.java`。口令以 PBKDF2WithHmacSHA256 + "
     "16 字节随机盐 + 120000 次迭代生成，存储格式为 pbkdf2$迭代次数$盐$密钥，校验使用 MessageDigest.isEqual 常量时间比较；"
     "登录失败统一提示“用户名或密码错误”，不泄露账号是否存在。")
code_block("""public User login(String username, String password) {
    if (username == null || username.isBlank()
            || password == null || password.isEmpty()) {
        throw new AuthException("用户名和密码不能为空");
    }
    User user = txManager.execute(conn -> new DaoFactory(conn)
                    .userDao().findByUsername(username.trim()))
            .orElseThrow(() -> new AuthException("用户名或密码错误"));
    if (!PasswordUtil.verify(password, user.getPasswordHash())) {
        throw new AuthException("用户名或密码错误");
    }
    return user;
}""")
h3("（2）F03 提交预约：设备锁 + 数据库行锁 + 策略校验 + 事务")
para("文件：`service/impl/ReservationServiceImpl.java` 的 reserve()。方法先获取设备级 ReentrantLock，在事务中依次锁定用户行"
     "与设备行（FOR UPDATE），加载用户、设备、实验室、占用预约、维护记录与有效预约数，委托 ReservationPolicy 校验，"
     "通过后插入 RESERVED 预约；校验失败抛出的业务异常由事务模板回滚，锁在 finally 中释放，通知在提交后发送。")
code_block("""public Reservation reserve(long userId, long equipmentId,
                           LocalDateTime start, LocalDateTime end) {
    ReentrantLock lock = lockManager.lockFor(equipmentId);
    lock.lock();
    try {
        LocalDateTime now = LocalDateTime.now(clock);
        ReserveOutcome outcome = txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            // 先锁用户行，再锁设备行（FOR UPDATE），固定锁顺序
            User user = dao.userDao().lockById(userId).orElseThrow();
            dao.equipmentDao().lockById(equipmentId).orElseThrow();
            Equipment equipment = dao.equipmentDao()
                    .findById(equipmentId).orElseThrow();
            Lab lab = dao.labDao().findById(equipment.getLabId())
                    .orElseThrow();
            var existing = dao.reservationDao()
                    .findBlockingByEquipment(equipmentId);
            var maintenances = dao.maintenanceDao()
                    .findByEquipment(equipmentId);
            int activeCount = dao.reservationDao().countActiveByUser(userId);
            reservationPolicy.validate(new ReservationContext(user, equipment,
                    lab, start, end, now, existing, maintenances, activeCount));
            Reservation toCreate = Reservation.create(userId, equipmentId,
                    start, end, now);
            long id = dao.reservationDao().insert(toCreate);
            Reservation saved = dao.reservationDao().findById(id).orElseThrow();
            return new ReserveOutcome(saved, recipient(user));
        });
        Reservation saved = outcome.reservation();
        notifier.send(outcome.recipient(), "预约成功",
                "预约号 #" + saved.getId());
        return saved;
    } finally {
        lock.unlock();
    }
}""", size=8.0)
h3("（3）F06/F07 归还结算：逾期分钟、扣分、信用流水与防重复扣分")
para("文件：`service/impl/ReservationServiceImpl.java` 的 finish()；`service/policy/DefaultPenaltyPolicy.java`。归还时锁定"
     "预约行与用户行，先计算逾期分钟数与扣分（便携设备 5 分/小时、固定设备 2 分/小时，向上取整、封顶 20），再执行条件"
     "UPDATE 将状态改为 COMPLETED（仅 IN_USE/OVERDUE 可更新），并按实际扣分更新 sys_user.credit_score、写入 credit_log；"
     "重复归还时状态已变化，finish 抛 ConflictException 且不会再次扣分。")
code_block("""Reservation reservation = dao.reservationDao()
        .findByIdForUpdate(reservationId).orElseThrow();
requireOwner(reservation, userId, "归还");
Equipment equipment = dao.equipmentDao()
        .findById(reservation.getEquipmentId()).orElseThrow();
User user = dao.userDao().lockById(reservation.getUserId())
        .orElseThrow();
long overdueMinutes = reservation.overdueMinutes(now);
int penalty = penaltyPolicy.overduePenalty(equipment, overdueMinutes);
reservation.finish(now);
if (dao.reservationDao().finish(reservationId, now) != 1) {
    throw new ConflictException("预约状态已变化，请刷新后重试");
}
int before = user.getCreditScore();
int creditAfter = before;
int actualPenalty = 0;
if (penalty < 0) {
    creditAfter = user.applyCreditDelta(penalty);
    actualPenalty = creditAfter - before;
    if (actualPenalty != 0) {
        dao.userDao().updateCreditScore(user.getId(), creditAfter);
        String reason = "逾期归还 " + overdueMinutes + " 分钟";
        dao.creditLogDao().insert(new CreditLog(null, user.getId(),
                reservationId, actualPenalty, creditAfter, reason, now));
    }
}
Reservation saved = dao.reservationDao().findById(reservationId)
        .orElseThrow();
return new ReturnResult(saved, overdueMinutes, actualPenalty, creditAfter);""", size=8.0)
h3("（4）F08 维护登记：管理员权限 + 冲突检测")
para("文件：`service/impl/AdminServiceImpl.java` 的 addMaintenance()。方法先校验时间对齐、不早于当前与原因非空，"
     "随后获取设备锁并在事务中校验管理员角色、锁定设备行，检查维护时段既不与已有维护重叠，也不覆盖任何有效预约，"
     "避免管理员登记维护时破坏已有预约；登记成功后返回带设备名与管理员名的记录。")
code_block("""requireAdmin(dao, adminUserId);
dao.equipmentDao().lockById(equipmentId)
        .orElseThrow(() -> new NotFoundException("设备不存在"));
for (MaintenanceRecord record
        : dao.maintenanceDao().findByEquipment(equipmentId)) {
    if (record.overlaps(start, end)) {
        throw new ConflictException("该时段已存在维护记录");
    }
}
for (Reservation r
        : dao.reservationDao().findBlockingByEquipment(equipmentId)) {
    if (r.isBlocking() && r.overlaps(start, end)) {
        throw new ConflictException("该时段存在有效预约，不能登记维护");
    }
}
long id = dao.maintenanceDao().insert(new MaintenanceRecord(null,
        equipmentId, adminUserId, start, end, reason, now));
return dao.maintenanceDao().findById(id).orElseThrow();""", size=8.0)
para("其余功能（F02 查询、F04 取消、F05 列表、F08 设备管理）均遵循相同模式：RequestRouter 解析参数后调用对应 Service，"
     "Service 在 TransactionManager 内完成校验与持久化，异常统一由 RequestRouter 转换为错误码响应。")

h2("5.3 多线程与网络编程")
h3("（1）多线程设计与实现")
para("**应用场景一：服务端连接并发处理。** LabServer 使用 Executors.newFixedThreadPool(server.pool.size)（默认 8，"
     "线程命名为 rpc-worker-N）处理客户端连接，accept 线程每接收一个 Socket 就提交一个 ClientHandler 任务；"
     "ClientHandler 内按行读取 JSON 请求、调用 RequestRouter 并写回响应。SessionManager 使用 ConcurrentHashMap 保存"
     "令牌会话，多个工作线程可同时登录、查询而互不阻塞。")
para("**应用场景二：并发预约与配额控制。** EquipmentLockManager 以 ConcurrentHashMap<Long, ReentrantLock> 为每台设备"
     "维护可重入锁，预约与维护登记先 lock 再进入事务，finally 中 unlock；事务内还通过 UserDao.lockById 与"
     " EquipmentDao.lockById 执行 SELECT ... FOR UPDATE。设备行锁保证同一设备同一时段的冲突检查与插入原子，用户行锁保证"
     "同一用户并发预约不同设备时“有效预约数上限”不被突破（缺陷 D02 的修复）。锁顺序固定为“用户行 → 设备行”，与归还路径"
     "“预约行 → 用户行”不构成循环等待。")
para("**应用场景三：定时任务。** LabServer 创建单线程 ScheduledExecutorService（守护线程），以 scheduleWithFixedDelay "
     "每 30 秒调用 ReservationTaskService.processDueTasks()：先处理超过宽限期的 RESERVED 预约并扣 10 分，再标记超过"
     "结束时间的 IN_USE 预约为 OVERDUE。每条候选记录在独立事务中处理，使用条件 UPDATE（WHERE status=旧状态）判定成功，"
     "重复执行幂等；runScheduledTask 捕获 Throwable 并记录日志，防止单次异常终止调度线程。")
para("**运行验证**：ConcurrencyIntegrationTest 使用 ExecutorService + CountDownLatch 让线程同时发起请求——IT-CONC-01 "
     "10 线程抢同一设备同一时段，仅 1 成功、9 个 CONFLICT；IT-CONC-02 5 线程同时归还同一逾期预约，仅 1 次成功且只扣一次"
     "分、只写一条流水；IT-CONC-03 同一用户两笔逾期预约并发归还，两次扣分均生效（信用分 100→93）；IT-CONC-04 同一用户"
     "5 线程预约 5 台不同设备，仅 2 个成功，验证配额上限；IT-SOCK-05 另以 5 个独立 Socket 客户端并发预约，结果同为 1 成功"
     "4 冲突。")
h3("（2）网络编程设计与实现")
para("**通信架构**：服务端由 LabServer 绑定 ServerSocket（默认端口 9527，传入 0 时由系统分配空闲端口便于测试）；客户端"
     " ServerConnection 通过 Socket 连接并设置 5 秒连接超时，使用 BufferedReader/BufferedWriter 按 UTF-8 读写，每行一个 JSON。"
     "ClientHandler 对每个请求解析为 Request（action、token、data），交给 RequestRouter 处理后序列化为 Response 写回。")
para("**协议格式**：请求 {\"action\":\"RESERVE\",\"token\":\"...\",\"data\":{\"equipmentId\":1,\"start\":\"2026-12-23 10:00\","
     "\"end\":\"2026-12-23 12:00\"}}；成功响应 {\"success\":true,\"code\":\"OK\",\"message\":\"预约成功\",\"data\":{...}}；"
     "失败响应 {\"success\":false,\"code\":\"CONFLICT\",\"message\":\"该时段已被预约，请选择其他时段\"}。错误码包括 "
     "VALIDATION_ERROR、CONFLICT、NOT_FOUND、AUTH_FAILED、FORBIDDEN、BAD_REQUEST、INTERNAL_ERROR。")
para("**鉴权与异常处理**：除 PING、LOGIN、LOGOUT 外的请求均需 token，SessionManager 校验失败抛 AuthException；"
     "LOGIN 成功生成 32 位 UUID 令牌，LOGOUT 移除会话。RequestRouter 捕获 BusinessException 转为对应错误码响应，"
     "捕获 JsonParseException 返回 BAD_REQUEST，其余异常记录服务端日志并返回 INTERNAL_ERROR；客户端通信异常会输出"
     "“[错误] 与服务器通信失败”并返回菜单，不会崩溃。")
para("**运行验证**：SocketServerIntegrationTest 在随机端口启动真实 LabServer，使用 ServerConnection 完成心跳与未登录拦截、"
     "登录/错误口令/登出令牌失效、学生端到端（查询实验室与设备、预约、冲突拒绝、时段查询、参数缺失与未知操作）、管理员"
     "端到端（权限隔离、信用调整、设备新增、维护登记）、通过 Socket 归还逾期设备并返回扣分结果、5 个 Socket 客户端并发抢约等"
     "测试（IT-SOCK-01～05），全部通过。")

h2("5.4 实现效果")
para("以下截图均由真实运行产生的终端输出渲染得到，原始文本保存在 docs/evidence/demo_*.txt。演示前通过 sql/init.sql 重置"
     "样例数据；图 5-3 的逾期场景额外用 SQL 预置了一条“使用中且已超时 50 分钟”的预约作为演示准备。")
figure(SHOTS / "screenshot_student_reserve.png",
       "图 5-1 学生端运行效果（F01/F02/F03/F05：登录→查看实验室→筛选设备→查看占用时段→提交预约→我的预约）", max_width=13.2)
para("图 5-1 展示了学生 student01（张浩，信用分 100）的完整流程：登录后查看 3 个实验室；按“实验室 1 + 固定设备 + 可用”"
     "筛选出 2 台设备；查询设备 2 的占用时段看到已有预约；为设备 1 预约次日 10:00–12:00 成功生成预约号 #4；"
     "“我的预约”同时显示新预约与历史已完成预约。")
figure(SHOTS / "screenshot_student_conflict.png",
       "图 5-2 时段冲突与取消预约运行效果（F03/F04/F05：冲突被拒绝→预约另一时段→取消→我的预约）", max_width=13.2)
para("图 5-2 中，student02（李娜）尝试预约设备 2 的 09:30–10:30，与已有预约 09:00–11:00 重叠，系统拒绝并提示"
     "“该时段已被预约，请选择其他时段”；随后预约设备 1 的 10:00–11:00 成功（#4），再取消该预约，状态变为“已取消”，"
     "“我的预约”中保留了原始记录用于审计。")
figure(SHOTS / "screenshot_student_return.png",
       "图 5-3 归还逾期设备与信用分结算运行效果（F06/F07：我的预约→归还→逾期扣分与信用分更新）", max_width=13.2)
para("图 5-3 中，学生归还已超时 50 分钟的便携设备预约 #4，系统返回“逾期分钟数：50，本次扣分：-5，当前信用分：95”，"
     "再次查看“我的预约”状态变为“已完成”并记录归还时间。")
figure(SHOTS / "screenshot_admin_credit.png",
       "图 5-4 管理员端运行效果（F08/F07：用户列表→调整信用分→查看信用流水）", max_width=13.2)
para("图 5-4 中，管理员 admin 查看 6 个用户的角色、院系与信用分配额；对用户 5（student02，原 90 分）扣减 10 分并填写原因"
     "“预约提醒扣分”，返回当前 80 分；随后查询其信用流水，看到流水号、时间、变动值、变动后余额与原因。")
figure(SHOTS / "screenshot_admin_equipment.png",
       "图 5-5 管理员端运行效果（F08：新增设备→登记维护时段→查看维护记录与全部预约）", max_width=13.2)
para("图 5-5 中，管理员新增便携设备 TAB-B201-03（绘图板）获得设备编号 #9；为设备 6 登记次日 14:00–16:00 的维护时段"
     "“例行校准”并成功返回维护记录 #2；随后查看全部维护记录（含样例数据中的 #1）与全部预约列表。")

# ================================================================ 6 软件测试与问题排查
h1("6 软件测试与问题排查")
h2("6.1 测试环境与策略")
para("测试环境：Linux（Fedora）、OpenJDK 25 运行时 / OpenJDK 27 编译（release 17）、Maven 3.9.9、JUnit Jupiter 5.14.5、MySQL 26.10.0"
     "（Docker 容器 java-JDBC，测试库 labres_test），使用 Maven Surefire 3.7.0 执行，JVM 时区固定 Asia/Shanghai。")
para("测试策略：**单元测试**不依赖数据库与网络，测试领域模型（角色/设备多态、Reservation 状态机）、策略（预约规则、"
     "信用处罚）、口令哈希与时间工具，使用固定时间点覆盖正常、边界与异常输入；**集成测试**连接真实 MySQL 测试库，"
     "每个用例前由 TestDatabase 重建表结构并创建夹具（5 个用户、1 个实验室、2 台设备），覆盖 DAO CRUD/约束/事务回滚、"
     "业务层固定时钟流程、管理员业务、定时任务、并发抢约/归还以及真实 Socket 端到端流程。测试代码按被测层次组织在"
     " src/test/java/edu/cjsy/labres 下，共 12 个测试类、59 个测试方法（30 个单元测试 + 29 个集成测试）。")

h2("6.2 单元测试与集成测试记录")
para("主要单元测试用例记录如表 6-1 所示（完整 30 个单元测试方法见各测试类源码）。")
add_table(
    ["用例编号/类型", "需求或测试对象", "输入及操作", "预期结果", "实际结果", "结论"],
    [
        ["UT-PWD-02/单元", "F01 口令校验", "正确口令与错误口令分别 verify", "正确 true，错误 false", "与预期一致", "通过"],
        ["UT-PWD-03/单元", "F01 随机盐", "同一明文两次 hash 并分别 verify", "两哈希不同且均可通过校验", "与预期一致", "通过"],
        ["UT-TIME-01/单元", "时间格式", "合法、非法格式与非法日期 parse", "合法通过，非法抛 ValidationException", "与预期一致", "通过"],
        ["UT-TIME-03/单元", "区间重叠", "部分重叠、包含、相同、相邻、分离", "前三者 true，相邻与分离 false", "与预期一致", "通过"],
        ["UT-DOM-01/单元", "F03 角色配额多态", "Student/Teacher/Admin 调用配额方法", "4h/2/3、8h/4/7、12h/10/30", "与预期一致", "通过"],
        ["UT-DOM-03/单元", "F07 设备多态", "Fixed/Portable 调用时长、费率、提示", "8h/2 分/实验室内；12h/5 分/归还", "与预期一致", "通过"],
        ["UT-RES-02/单元", "F06 签到窗口", "开始前、宽限期边界、超期、重复签到", "前拒绝；边界成功 IN_USE；超期与重复拒绝", "与预期一致", "通过"],
        ["UT-RES-03/单元", "F04 取消规则", "未开始取消、开始后取消、重复取消", "仅未开始成功 CANCELLED，其余拒绝", "与预期一致", "通过"],
        ["UT-RES-05/单元", "F07 状态迁移", "各状态下 markNoShow / markOverdue", "仅 RESERVED→NO_SHOW、IN_USE→OVERDUE", "与预期一致", "通过"],
        ["UT-RES-06/单元", "F07 逾期分钟", "结束前、恰好结束、+1 分钟、+61 分钟", "依次为 0、0、1、61 分钟", "与预期一致", "通过"],
        ["UT-POL-03/单元", "F03 时间校验", "非 30 分钟对齐、开始早于当前", "均抛 ValidationException 且提示准确", "与预期一致", "通过"],
        ["UT-POL-06/单元", "F03 时长上限", "学生 5h、教师 5h、管理员便携 13h", "超 min(角色,设备) 拒绝，其余通过", "与预期一致", "通过"],
        ["UT-POL-07/单元", "F07 信用门槛", "信用分 59 与 60 时预约", "59 拒绝、60 通过", "与预期一致", "通过"],
        ["UT-POL-09/单元", "F03/F08 维护冲突", "维护重叠、相邻前、相邻后", "重叠拒绝，两种相邻通过", "与预期一致", "通过"],
        ["UT-POL-10/单元", "F03 预约冲突", "重叠、被包含、相邻、已取消、未签到", "重叠/包含拒绝；相邻/已取消/未签到通过", "与预期一致", "通过"],
        ["UT-PEN-03/单元", "F07 逾期计费", "1/60/61 分钟分别作用于固定与便携设备", "-2/-2/-4 与 -5/-5/-10", "与预期一致", "通过"],
        ["UT-PEN-04/单元", "F07 单次封顶", "便携 10h、固定 10h 逾期归还", "均封顶 -20 分", "与预期一致", "通过"],
    ],
    widths=[2.5, 2.3, 4.0, 3.7, 2.0, 1.5],
    caption_text="表 6-1 单元测试用例记录（节选）",
    font_size=8.0,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER],
)
para("主要集成测试用例记录如表 6-2 所示（完整 29 个集成测试方法见各测试类源码与测试日志）。")
add_table(
    ["用例编号/类型", "需求或测试对象", "输入及操作", "预期结果", "实际结果", "结论"],
    [
        ["IT-DAO-03/集成", "预约 DAO 与 CAS", "插入→联表查询→条件更新/签到/归还", "字段与影响行数正确，重复更新返回 0", "与预期一致", "通过"],
        ["IT-DAO-05/集成", "可空外键与流水", "插入 reservation_id=NULL 的流水并查询", "还原为 null，按用户倒序返回", "与预期一致", "通过"],
        ["IT-DAO-06/集成", "约束与事务回滚", "重复用户名、非法外键、CHECK、抛异常回滚", "约束异常被包装；回滚后无残留记录", "与预期一致", "通过"],
        ["IT-RES-02/集成", "F03 冲突与相邻", "同设备同/重叠/相邻时段、跨设备同时段", "冲突拒绝；相邻与跨设备成功", "与预期一致", "通过"],
        ["IT-RES-04/集成", "F04 取消释放时段", "本人取消、越权取消、开始后取消、他人再预约", "仅本人未开始成功；时段释放后可被再约", "与预期一致", "通过"],
        ["IT-RES-05/集成", "F06 签到窗口", "11:00 预约在 10:59/11:10/11:16 签到", "前两次按规则，11:16 拒绝且状态不变", "与预期一致", "通过"],
        ["IT-RES-07/集成", "F06/F07 逾期归还", "便携设备 12:30 归还（结束 12:00），再次归还", "逾期 30 分扣 -5、余额 95、流水 1 条；重复归还失败不重复扣分", "与预期一致", "通过"],
        ["IT-RES-08/集成", "F07 费率与下限", "固定设备逾期 1 分；3 分用户便携逾期 2h", "-2 分；仅扣 3 分至 0，流水 delta=-3", "与预期一致", "通过"],
        ["IT-ADM-02/集成", "F08 维护登记", "越权、过去、未对齐、重叠维护、覆盖预约", "分别返回对应异常；合法/相邻维护成功", "与预期一致", "通过"],
        ["IT-ADM-03/集成", "F07 信用调整", "-10、+15 超上限、边界 +5、扣至 55 后预约", "信用与流水正确，超上限截断，55 分预约被拒", "与预期一致", "通过"],
        ["IT-TASK-01/集成", "F07 未签到任务", "超宽限 RESERVED、宽限内 RESERVED；重复执行", "仅前者 NO_SHOW 扣 10，重复执行不再扣分", "与预期一致", "通过"],
        ["IT-TASK-02/集成", "F07 逾期任务", "超结束 IN_USE、恰好结束；任务后再归还", "前者标记 OVERDUE 并在归还时扣 5 分；后者不受影响", "与预期一致", "通过"],
        ["IT-CONC-01/集成", "F03 并发抢约", "10 线程同设备同时段预约", "1 成功、9 CONFLICT，库中 1 条 RESERVED", "与预期一致", "通过"],
        ["IT-CONC-02/集成", "F06 并发归还", "5 线程归还同一逾期预约", "1 成功、4 CONFLICT，只扣一次分写 1 条流水", "与预期一致", "通过"],
        ["IT-CONC-03/集成", "F07 并发扣分", "同一用户两笔逾期预约并发归还", "两次扣分均生效，信用 100→93，流水 2 条", "与预期一致", "通过"],
        ["IT-CONC-04/集成", "F03 并发配额", "同一用户 5 线程预约 5 台不同设备", "仅 2 成功、3 CONFLICT（上限 2）", "修复 D02 后一致", "通过"],
        ["IT-SOCK-01/集成", "F01 网络鉴权", "PING、未登录、错误口令、登出后再请求", "响应码 AUTH_FAILED/OK 正确，令牌失效", "与预期一致", "通过"],
        ["IT-SOCK-02/集成", "网络端到端学生流程", "登录→查询→预约→冲突→时段→归还校验→非法参数", "各响应与业务状态、错误码正确", "与预期一致", "通过"],
        ["IT-SOCK-03/集成", "网络端到端管理流程", "越权访问、信用调整、新增设备、维护登记", "越权 FORBIDDEN，其余成功且数据一致", "与预期一致", "通过"],
        ["IT-SOCK-04/集成", "网络归还逾期设备", "归还逾期 50 分钟预约并重复归还", "逾期 50 分扣 -5、余额 95；重复归还 CONFLICT", "与预期一致", "通过"],
        ["IT-SOCK-05/集成", "网络并发抢约", "5 个 Socket 客户端并发预约同一时段", "1 成功、4 CONFLICT，库中 1 条 RESERVED", "与预期一致", "通过"],
    ],
    widths=[2.5, 2.3, 4.0, 3.7, 2.0, 1.5],
    caption_text="表 6-2 集成测试用例记录（节选）",
    font_size=8.0,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER],
)
para("测试代码路径：src/test/java/edu/cjsy/labres。执行命令 `mvn clean test`，最终全量执行 59 个用例，通过 59、失败 0、"
     "错误 0、跳过 0（30 个单元测试 + 29 个集成测试），构建结果 BUILD SUCCESS。完整日志保存在"
     " docs/evidence/final-test-run.txt，运行摘要如图 6-1 所示。")
figure(SHOTS / "screenshot_tests.png", "图 6-1 Maven 全量测试运行结果（59 个用例全部通过）", max_width=14.8)

h2("6.3 缺陷记录与复测")
para("开发与测试过程中真实发现并处理了 4 个问题（D01–D04），记录了现象、定位、修复与复测结果，详细过程见"
     " docs/dev-log.md。需要说明的是：首次全量执行 59 个用例时有 5 个失败，其中 1 个为产品并发缺陷 D02，其余 4 个为测试"
     "代码自身问题（如断言期望值写错、篡改哈希只改了 Base64 填充位等），均已修正且不计入产品缺陷。")
add_table(
    ["缺陷编号/关联用例", "现象及复现步骤", "原因及定位方法", "修复措施", "复测结果及状态"],
    [
        ["D01 / IT-DAO-05",
         "代码走查发现：查询 reservation_id 为 NULL 的信用流水时可能被还原为 0",
         "JdbcCreditLogDao.findByUser 先多次读取其他列后才调用 rs.wasNull()，而 wasNull() 仅对最近一次读取列有效，此时检查的是 user_id",
         "先读取 reservation_id 到局部变量并立即 wasNull() 判断，再读取其他列",
         "IT-DAO-05 断言 reservationId == null 通过；已关闭"],
        ["D02 / IT-CONC-04",
         "5 线程对同一用户、5 台不同设备并发预约，结果 [OK, OK, OK, OK, OK]，突破学生 2 个有效预约上限",
         "原实现只按设备行加锁，不同设备锁不同行并行执行，countActiveByUser 均读到 0；由并发用例稳定复现",
         "reserve 事务内先 userDao.lockById 锁定用户行，再锁设备行，固定锁顺序；用 ID 绑定的并发测试验证",
         "修复后 2 成功 3 CONFLICT；全量 59 通过；修复前日志见 docs/evidence/before-fix-concurrency.txt；已关闭"],
        ["D03 / IT-SOCK-04",
         "Socket 归还用例偶发失败在 overdueMinutes ≥ 50 断言（期望 true 实际 false），单独重跑时好时坏",
         "测试用含纳秒的 LocalDateTime.now() 构造 end_time，MySQL DATETIME 不保存小数秒并四舍五入，end_time 偶发被取整到下一秒，逾期分钟变为 49",
         "测试数据时间改为 withNano(0)；生产预约时间本身为 30 分钟对齐的整点/半点，不受影响",
         "连续重复运行该用例与全量测试均通过；已关闭"],
        ["D04 / CLI 演示",
         "首次真实 CLI 演示记录中实验室编号显示为 1.0、2.0、3.0",
         "Gson 反序列化到 Map<String,Object> 时数字变为 Double，showLabs() 用 String.valueOf 直接输出",
         "showLabs() 改用 num(lab.get(\"id\")) 按 long 输出",
         "重新捕获演示记录编号显示 1/2/3，其余输出正常；已关闭"],
    ],
    widths=[2.1, 3.1, 4.4, 3.5, 2.9],
    caption_text="表 6-3 缺陷记录与复测结果",
    font_size=7.9,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
               WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT],
)

h2("6.4 测试结论")
para("功能完成情况：F01–F08 全部实现并通过单元测试与集成测试验证，最终 59 个用例全部通过（通过率 100%），未发现未修复的"
     "已知功能缺陷；D01–D04 均已修复并复测关闭。数据库约束、事务回滚、状态机边界、策略规则、定时任务幂等性、并发抢约与"
     "并发扣分、Socket 端到端与网络并发均得到真实验证；样例数据登录与 5 个 CLI 演示场景均成功运行。")
para("未测试内容与局限：（1）未进行大规模长时间压力测试（如百级并发、数小时稳定性），仅覆盖 5–10 线程的功能性并发验证；"
     "（2）未引入 JaCoCo 等覆盖率工具做行覆盖统计；（3）未对数据库连接池、断网重连、服务端异常退出等网络异常做故障注入；"
     "（4）命令行客户端仅进行脚本化交互验证，未覆盖人工终端环境下的所有异常输入。后续可补充 JMeter 压测、JaCoCo 覆盖率门禁、"
     "连接池（HikariCP）与持续集成流水线，并将集成测试接入独立测试数据库容器。")

# ================================================================ 7 工程规范、总结与反思
h1("7 工程规范、总结与反思")
h2("7.1 代码质量与工程规范")
para("**包与命名规范**：根包为 edu.cjsy.labres，按 config/domain/exception/util/dao/service/protocol/server/client 划分子包；"
     "类名使用大驼峰（如 ReservationServiceImpl、DefaultReservationPolicy、JdbcReservationDao），方法名小驼峰（reserve、"
     "findByIdForUpdate），常量全大写下划线（NO_SHOW_PENALTY、SLOT_MINUTES），布尔方法以 is/can 开头（isBlocking、"
     "canReserveByCredit）；接口以能力命名，实现类以 Impl/Jdbc 为后缀。")
para("**格式与注释**：统一 UTF-8 编码与 4 空格缩进，无制表符混用；类、关键方法与状态迁移均有 Javadoc 或中文注释，说明"
     "业务规则、并发控制原因与异常语义（如 ReservationServiceImpl.reserve 对用户行/设备行锁的注释、Reservation 类对状态机的"
     "注释、TransactionManager 对事务模板的注释）。")
para("**异常处理与资源关闭**：业务异常通过层次化 BusinessException 子类表达，控制层统一转换错误码；DAO 中所有 Connection、"
     "PreparedStatement、ResultSet 均使用 try-with-resources 关闭（如 JdbcReservationDao、TransactionManager.execute）；"
     "定时任务与网络请求处理均捕获异常并记录日志，避免线程意外终止。")
para("**可维护性与可测试性**：依赖通过构造方法注入并由 AppContext 统一装配；业务时间通过 Clock 注入，集成测试可使用固定"
     "时钟（TestContexts.at）精准覆盖签到宽限、提前天数等边界；策略接口、通知接口、DAO 接口均可在测试中替换；领域实体"
     "属性私有且不提供任意 setter，状态只能经 checkIn/cancel/finish 等受控方法迁移。")
para("**数据脱敏与配置安全**：口令使用 PBKDF2 加盐哈希存储且输入在交互终端隐藏（ConsoleClient.readPassword），服务端"
     "响应与日志中不输出口令哈希；SQL 全部参数化；数据库连接信息集中放在 db.properties，仅包含本地课程演示账号"
     "（labres/labres123，由脚本创建）并支持环境变量覆盖，仓库不包含任何真实账号密码；样例用户、设备与预约记录均为虚构。")

h2("7.2 项目总结与反思")
para("**完成的工作**：本项目独立完成了从需求分析、架构与数据库设计、面向对象建模、编码实现到测试与文档的全过程。"
     "具体包括：设计 6 张表的第三范式数据库与初始化脚本；实现用户与设备两套继承体系及策略/通知/DAO 接口；基于 JDBC "
     "事务与行锁实现预约、取消、签到、归还、信用处罚、设备维护等 8 项功能；实现 TCP Socket 服务端（线程池、会话管理、"
     "行分隔 JSON 协议）与命令行客户端；编写 59 个 JUnit 测试用例并记录真实缺陷 D01–D04；使用 PlantUML 绘制 7 张设计"
     "图表并完成本报告的撰写与排版。说明：代码初稿、图表脚本与报告排版在 AI 编程助手辅助下完成，所有设计取舍、运行结果、"
     "测试统计与缺陷记录均经本人实际执行与逐项核对，文责由本人承担。")
para("**学习收获与难点**：一是把课堂上的继承、多态与接口落到真实约束上——用户配额与设备费率通过抽象方法实现，策略层"
     "不写类型判断；二是理解了“检查后写入”在并发下并不安全，D02 让我们认识到锁的粒度必须覆盖所有被检查的共享状态，"
     "最终采用“JVM 设备锁 + 数据库用户/设备/预约行锁 + 条件 UPDATE”的多层防护并固定加锁顺序；三是通过集成测试与固定"
     "时钟掌握了事务边界、幂等性与可测试性设计；四是在真实演示中发现并修复客户端数字显示（D04）与时间精度（D03）等"
     "细节问题，体会到“能运行”与“可交付”之间的差距。")
para("**不足与改进方向**：当前仅支持同一天、30 分钟粒度的预约，后续可支持跨天与周期预约；每次事务新建 JDBC 连接，性能"
     "有限，可引入 HikariCP 连接池；会话保存在内存，可改为持久化或 JWT；命令行客户端可替换为 Swing/Web 前端并复用现有"
     "协议与业务层；此外可增加开始前提醒、设备使用统计报表与更完整的压力/故障注入测试。创新点在于以设备级锁 + 行锁 + "
     "CAS 的组合保证并发一致，并将规则与处罚封装为可替换策略接口，同时通过可重复的脚本化演示与真实缺陷记录实现可追溯"
     "的验证过程。")

h2("7.3 参考资料及第三方资源")
para("项目使用的参考资料、第三方依赖及复用情况如表 7-1 所示，遵守相关开源许可与学术诚信规范。")
add_table(
    ["类别", "名称、出处/链接或版本", "使用位置及用途"],
    [
        ["参考资料", "Java Platform SE 17 API Documentation（https://docs.oracle.com/en/java/javase/17/docs/api/）",
         "时间 API（LocalDateTime/Duration）、集合、并发（ReentrantLock/ExecutorService）、JDBC 基础类用法"],
        ["参考资料", "MySQL 8.0 Reference Manual（https://dev.mysql.com/doc/refman/8.0/en/）",
         "表结构设计、ENUM、CHECK 约束、外键、事务隔离与 SELECT ... FOR UPDATE 语法"],
        ["参考资料", "JUnit 5 User Guide（https://junit.org/junit5/docs/current/user-guide/）",
         "测试注解、断言、生命周期、超时与并发测试写法"],
        ["参考资料", "OWASP Password Storage Cheat Sheet（https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html）",
         "PBKDF2WithHmacSHA256、随机盐与迭代次数的选型依据"],
        ["参考资料", "PlantUML 官方文档（https://plantuml.com/）",
         "架构图、E-R 图、UML 类图、时序图与活动图语法"],
        ["复用代码", "无外部复用代码", "项目源代码、SQL 脚本、PlantUML 源码均为本次课程设计编写"],
        ["第三方依赖", "MySQL Connector/J 26.10.0（Maven Central，GPLv2 with Universal FOSS Exception）",
         "运行时 JDBC 驱动，连接 MySQL 数据库"],
        ["第三方依赖", "Gson 2.15.0（Maven Central，Apache License 2.0）",
         "运行时 JSON 序列化与反序列化（protocol 包）"],
        ["第三方依赖", "JUnit Jupiter 5.14.5（Maven Central，Eclipse Public License 2.0）",
         "仅测试范围，编写与执行单元测试/集成测试"],
        ["第三方依赖", "Apache Maven 3.9.9 及 compiler 3.16.0 / surefire 3.7.0 / shade 3.6.2",
         "构建、测试执行与可执行 JAR 打包"],
        ["AI 辅助工具", "AI 编程助手（WorkBuddy）",
         "辅助生成代码初稿、图表脚本与报告初稿；全部内容经实际运行、测试与核对后采用"],
    ],
    widths=[2.0, 7.2, 6.8],
    caption_text="表 7-1 参考资料及第三方资源",
    font_size=8.3,
    col_align=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT],
)

# ================================================================ 附录
h1("附录：提交材料自查清单")
para("提交材料统一按“学号_姓名_项目名称”命名，报告、源代码、数据库脚本与运行说明相互对应，自查结果如下。", indent=False)
add_table(
    ["提交材料", "内容与核对要求", "自查"],
    [
        ["个人作品设计报告", "包含设计图、关键实现、测试与反思（本报告，含 7 张设计图、6 张运行/测试截图、全部表格）", "√"],
        ["完整项目源代码", "Maven 工程，能编译运行，含 pom.xml、主代码与 12 个测试类（59 个用例）", "√"],
        ["环境与启动说明", "README.md 明确 JDK/Maven/MySQL 版本、数据库初始化、测试、打包与启动步骤", "√"],
        ["数据库初始化脚本及样例数据", "sql/init.sql、schema.sql、sample_data.sql（虚构数据、PBKDF2 口令哈希、无敏感信息）", "√"],
        ["测试与复测记录", "docs/evidence/final-test-run.txt、docs/dev-log.md（D01–D04）、docs/screenshots 运行截图", "√"],
    ],
    widths=[3.6, 11.0, 1.4],
    caption_text="表 A-1 提交材料自查清单",
    font_size=8.8,
    col_align=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER],
)
para("建议提交命名：250223101156_张浩_实验室设备预约与管理系统。", indent=False)
para("本人确认报告由本人独立撰写，提交成果及测试记录真实，引用与复用情况已如实标注。", indent=False)

# 文档属性
doc.core_properties.title = "实验室设备预约与管理系统 作品设计报告"
doc.core_properties.author = "张浩"
doc.core_properties.subject = "Java程序设计综合课程设计"

doc.save(str(OUTPUT))
print("saved", OUTPUT)
