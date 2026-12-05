from html import escape
from pathlib import Path

from docx import Document
from docx.document import Document as _Document
from docx.table import Table as DocxTable
from docx.text.paragraph import Paragraph as DocxParagraph
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_JUSTIFY, TA_LEFT, TA_RIGHT
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import inch
from reportlab.pdfgen import canvas
from reportlab.platypus import (
    Image,
    LongTable,
    PageBreak,
    Paragraph,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
)


ROOT = Path(r"C:\Users\flore\Downloads\Multiagentes\Multiagentes-main")
DOCX = ROOT / "Practica08" / "Practica_08_Evaluacion_de_GAMA_Mariana_Flores_Lopez.docx"
IMAGE = ROOT / "Practica08" / "captura_gama_anotada.png"
OUTPUT_DIR = ROOT / "output" / "pdf"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
OUTPUT = OUTPUT_DIR / "Practica_08_Evaluacion_de_GAMA_Mariana_Flores_Lopez.pdf"

BLUE = colors.HexColor("#153B5B")
MID_BLUE = colors.HexColor("#2F6690")
PALE_BLUE = colors.HexColor("#EEF5FA")
BORDER = colors.HexColor("#D9D9D9")
TEXT = colors.HexColor("#1F2933")
MUTED = colors.HexColor("#5B6770")


def iter_block_items(parent):
    if isinstance(parent, _Document):
        parent_elm = parent.element.body
    else:
        raise TypeError("Unsupported parent")
    for child in parent_elm.iterchildren():
        if child.tag.endswith("}p"):
            yield DocxParagraph(child, parent)
        elif child.tag.endswith("}tbl"):
            yield DocxTable(child, parent)


def has_page_break(paragraph):
    return bool(paragraph._p.xpath('.//w:br[@w:type="page"]'))


def has_drawing(paragraph):
    return bool(paragraph._p.xpath(".//w:drawing"))


def xml_text(value):
    return escape(value).replace("\n", "<br/>")


base = getSampleStyleSheet()
styles = {
    "title": ParagraphStyle(
        "ReportTitle",
        parent=base["Title"],
        fontName="Helvetica-Bold",
        fontSize=22,
        leading=25,
        textColor=colors.black,
        alignment=TA_LEFT,
        spaceBefore=10,
        spaceAfter=5,
    ),
    "subtitle": ParagraphStyle(
        "Subtitle",
        parent=base["Normal"],
        fontName="Helvetica",
        fontSize=13,
        leading=16,
        textColor=BLUE,
        spaceAfter=15,
    ),
    "meta": ParagraphStyle(
        "Meta",
        parent=base["Normal"],
        fontName="Helvetica",
        fontSize=10.2,
        leading=12.5,
        textColor=TEXT,
        spaceAfter=2,
    ),
    "heading": ParagraphStyle(
        "Heading",
        parent=base["Heading1"],
        fontName="Helvetica-Bold",
        fontSize=15,
        leading=18,
        textColor=colors.black,
        spaceBefore=8,
        spaceAfter=6,
        keepWithNext=True,
    ),
    "body": ParagraphStyle(
        "Body",
        parent=base["BodyText"],
        fontName="Helvetica",
        fontSize=10.2,
        leading=13.2,
        textColor=TEXT,
        alignment=TA_JUSTIFY,
        spaceAfter=7,
    ),
    "caption": ParagraphStyle(
        "Caption",
        parent=base["Normal"],
        fontName="Helvetica-Oblique",
        fontSize=8.6,
        leading=10.5,
        textColor=MUTED,
        alignment=TA_CENTER,
        spaceBefore=4,
        spaceAfter=8,
    ),
    "source": ParagraphStyle(
        "Source",
        parent=base["Normal"],
        fontName="Helvetica",
        fontSize=8.4,
        leading=10.5,
        textColor=MUTED,
        spaceBefore=8,
    ),
    "table_header": ParagraphStyle(
        "TableHeader",
        parent=base["Normal"],
        fontName="Helvetica-Bold",
        fontSize=8.2,
        leading=9.4,
        textColor=colors.white,
        alignment=TA_CENTER,
    ),
    "table_cell": ParagraphStyle(
        "TableCell",
        parent=base["Normal"],
        fontName="Helvetica",
        fontSize=7.7,
        leading=9.3,
        textColor=TEXT,
        alignment=TA_LEFT,
    ),
    "table_cell_bold": ParagraphStyle(
        "TableCellBold",
        parent=base["Normal"],
        fontName="Helvetica-Bold",
        fontSize=7.7,
        leading=9.3,
        textColor=TEXT,
        alignment=TA_LEFT,
    ),
}


class HeaderFooterCanvas(canvas.Canvas):
    """Draw running furniture after page content so nothing can cover it."""

    def __init__(self, *args, **kwargs):
        super().__init__(*args, **kwargs)
        self._saved_page_states = []

    def showPage(self):
        self._saved_page_states.append(dict(self.__dict__))
        self._startPage()

    def save(self):
        for state in self._saved_page_states:
            self.__dict__.update(state)
            self._draw_header_footer()
            super().showPage()
        super().save()

    def _draw_header_footer(self):
        self.saveState()
        self.setFont("Helvetica-Bold", 8)
        self.setFillColor(MUTED)
        self.drawString(0.65 * inch, 10.55 * inch, "Sistemas Multiagentes, Práctica 08")
        self.setFont("Helvetica", 8)
        self.drawRightString(7.85 * inch, 0.36 * inch, f"Página {self._pageNumber}")
        self.restoreState()


def build_table(docx_table):
    raw = [[cell.text.strip() for cell in row.cells] for row in docx_table.rows]
    col_count = len(raw[0])
    if col_count == 2:
        widths = [2.35 * inch, 4.65 * inch]
        cell_style = ParagraphStyle(
            "SummaryCell",
            parent=styles["table_cell"],
            fontSize=9.1,
            leading=11,
        )
        bold_style = ParagraphStyle(
            "SummaryBold",
            parent=cell_style,
            fontName="Helvetica-Bold",
        )
        rows = []
        for r_idx, row in enumerate(raw):
            converted = []
            for c_idx, value in enumerate(row):
                if r_idx == 0:
                    style = styles["table_header"]
                elif c_idx == 0:
                    style = bold_style
                else:
                    style = cell_style
                converted.append(Paragraph(xml_text(value), style))
            rows.append(converted)
        table = Table(rows, colWidths=widths, repeatRows=1, hAlign="CENTER")
    else:
        widths = [1.38 * inch, 3.30 * inch, 2.32 * inch]
        rows = []
        for r_idx, row in enumerate(raw):
            converted = []
            for c_idx, value in enumerate(row):
                if r_idx == 0:
                    style = styles["table_header"]
                elif c_idx == 0:
                    style = styles["table_cell_bold"]
                else:
                    style = styles["table_cell"]
                converted.append(Paragraph(xml_text(value), style))
            rows.append(converted)
        table = LongTable(rows, colWidths=widths, repeatRows=1, hAlign="CENTER", splitByRow=1)

    table_style = [
        ("BACKGROUND", (0, 0), (-1, 0), BLUE),
        ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
        ("GRID", (0, 0), (-1, -1), 0.5, BORDER),
        ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
        ("LEFTPADDING", (0, 0), (-1, -1), 6),
        ("RIGHTPADDING", (0, 0), (-1, -1), 6),
        ("TOPPADDING", (0, 0), (-1, -1), 6),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
    ]
    for r_idx in range(1, len(raw)):
        table_style.append(("BACKGROUND", (0, r_idx), (-1, r_idx), colors.white if r_idx % 2 else PALE_BLUE))
    table.setStyle(TableStyle(table_style))
    return table


document = Document(DOCX)
story = []

for block in iter_block_items(document):
    if isinstance(block, DocxTable):
        story.append(build_table(block))
        story.append(Spacer(1, 8))
        continue

    if has_page_break(block):
        story.append(PageBreak())

    if has_drawing(block):
        img = Image(str(IMAGE), width=7.05 * inch, height=7.05 * inch * 1088 / 1440)
        img.hAlign = "CENTER"
        story.append(img)
        continue

    text = block.text.strip()
    if not text:
        continue

    style_name = block.style.name if block.style is not None else ""
    if style_name == "Title":
        story.append(Paragraph(xml_text(text), styles["title"]))
    elif style_name.startswith("Heading"):
        story.append(Paragraph(xml_text(text), styles["heading"]))
    elif text == "Reporte individual de análisis":
        story.append(Paragraph(xml_text(text), styles["subtitle"]))
    elif text.startswith(("Nombre:", "Asignatura:", "Fecha:")):
        label, value = text.split(":", 1)
        story.append(Paragraph(f"<b>{xml_text(label)}:</b>{xml_text(value)}", styles["meta"]))
    elif text.startswith("Figura 1."):
        story.append(Paragraph(xml_text(text), styles["caption"]))
    elif text.startswith("Fuente de apoyo:"):
        source = (
            '<b>Fuente de apoyo:</b> <link href="https://gama-platform.org/wiki/PredatorPrey" '
            'color="#2F6690"><u>GAMA Platform, tutorial oficial Predator Prey (versión 2025-06)</u></link>. '
            "Consulta: 2 de diciembre de 2026."
        )
        story.append(Paragraph(source, styles["source"]))
    elif text.startswith("Cada fila vincula"):
        intro_style = ParagraphStyle(
            "Intro",
            parent=styles["body"],
            fontSize=9.2,
            leading=11,
            textColor=MUTED,
            alignment=TA_LEFT,
        )
        story.append(Paragraph(xml_text(text), intro_style))
    else:
        story.append(Paragraph(xml_text(text), styles["body"]))

pdf = SimpleDocTemplate(
    str(OUTPUT),
    pagesize=letter,
    rightMargin=0.65 * inch,
    leftMargin=0.65 * inch,
    topMargin=0.70 * inch,
    bottomMargin=0.60 * inch,
    title="Evaluación de GAMA con Predator/Prey",
    author="Mariana Flores López",
    subject="Práctica 08 de Sistemas Multiagentes",
)
pdf.build(story, canvasmaker=HeaderFooterCanvas)
print(OUTPUT)
