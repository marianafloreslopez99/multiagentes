from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_ALIGN_VERTICAL, WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor


ROOT = Path(r"C:\Users\flore\Downloads\Multiagentes\Multiagentes-main")
OUT_DIR = ROOT / "Practica07"
OUT_DIR.mkdir(parents=True, exist_ok=True)
IMAGE = ROOT / "captura_netlogo_anotada.png"
OUTPUT = OUT_DIR / "Practica_07_Evaluacion_de_NetLogo_Mariana_Flores_Lopez_ENTREGA.docx"

BLUE = "153B5B"
MID_BLUE = "2F6690"
PALE_BLUE = "EEF5FA"
PALE_GRAY = "F6F7F8"
BORDER = "D9D9D9"
TEXT = "1F2933"
MUTED = "5B6770"


def set_cell_shading(cell, fill):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = tc_pr.find(qn("w:shd"))
    if shd is None:
        shd = OxmlElement("w:shd")
        tc_pr.append(shd)
    shd.set(qn("w:fill"), fill)


def set_cell_borders(cell, color=BORDER, size="8"):
    tc_pr = cell._tc.get_or_add_tcPr()
    borders = tc_pr.first_child_found_in("w:tcBorders")
    if borders is None:
        borders = OxmlElement("w:tcBorders")
        tc_pr.append(borders)
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        tag = f"w:{edge}"
        element = borders.find(qn(tag))
        if element is None:
            element = OxmlElement(tag)
            borders.append(element)
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), size)
        element.set(qn("w:space"), "0")
        element.set(qn("w:color"), color)


def set_cell_margins(cell, top=110, start=120, bottom=110, end=120):
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for margin, value in (("top", top), ("start", start), ("bottom", bottom), ("end", end)):
        node = tc_mar.find(qn(f"w:{margin}"))
        if node is None:
            node = OxmlElement(f"w:{margin}")
            tc_mar.append(node)
        node.set(qn("w:w"), str(value))
        node.set(qn("w:type"), "dxa")


def set_repeat_table_header(row):
    tr_pr = row._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)


def prevent_row_split(row):
    tr_pr = row._tr.get_or_add_trPr()
    cant_split = OxmlElement("w:cantSplit")
    cant_split.set(qn("w:val"), "true")
    tr_pr.append(cant_split)


def set_width(cell, inches):
    tc_pr = cell._tc.get_or_add_tcPr()
    tc_w = tc_pr.find(qn("w:tcW"))
    if tc_w is None:
        tc_w = OxmlElement("w:tcW")
        tc_pr.append(tc_w)
    tc_w.set(qn("w:w"), str(int(inches * 1440)))
    tc_w.set(qn("w:type"), "dxa")


def set_run_font(run, name="Aptos", size=10.5, bold=False, color=TEXT, italic=False):
    run.font.name = name
    run._element.get_or_add_rPr().rFonts.set(qn("w:ascii"), name)
    run._element.get_or_add_rPr().rFonts.set(qn("w:hAnsi"), name)
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.italic = italic
    run.font.color.rgb = RGBColor.from_string(color)


def add_page_number(paragraph):
    paragraph.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    run = paragraph.add_run("Página ")
    set_run_font(run, size=8.5, color=MUTED)
    fld_char1 = OxmlElement("w:fldChar")
    fld_char1.set(qn("w:fldCharType"), "begin")
    instr_text = OxmlElement("w:instrText")
    instr_text.set(qn("xml:space"), "preserve")
    instr_text.text = " PAGE "
    fld_char2 = OxmlElement("w:fldChar")
    fld_char2.set(qn("w:fldCharType"), "end")
    run._r.append(fld_char1)
    run._r.append(instr_text)
    run._r.append(fld_char2)


def clear_paragraph_borders(paragraph):
    p_pr = paragraph._p.get_or_add_pPr()
    p_bdr = p_pr.find(qn("w:pBdr"))
    if p_bdr is not None:
        p_pr.remove(p_bdr)


def add_heading(doc, text, level=1):
    p = doc.add_paragraph(style=f"Heading {level}")
    p.paragraph_format.space_before = Pt(8 if level == 1 else 5)
    p.paragraph_format.space_after = Pt(5)
    p.paragraph_format.keep_with_next = True
    r = p.add_run(text)
    set_run_font(r, size=15 if level == 1 else 12, bold=True, color="000000")
    return p


def add_body(doc, text, space_after=6, keep=False):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.line_spacing = 1.12
    p.paragraph_format.space_after = Pt(space_after)
    p.paragraph_format.keep_together = keep
    r = p.add_run(text)
    set_run_font(r)
    return p


def add_label_value(doc, label, value):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(2)
    r1 = p.add_run(label)
    set_run_font(r1, size=10.5, bold=True, color=BLUE)
    r2 = p.add_run(value)
    set_run_font(r2, size=10.5)
    return p


doc = Document()
section = doc.sections[0]
section.page_width = Inches(8.5)
section.page_height = Inches(11)
section.top_margin = Inches(0.65)
section.bottom_margin = Inches(0.65)
section.left_margin = Inches(0.65)
section.right_margin = Inches(0.65)

styles = doc.styles
normal = styles["Normal"]
normal.font.name = "Aptos"
normal._element.rPr.rFonts.set(qn("w:ascii"), "Aptos")
normal._element.rPr.rFonts.set(qn("w:hAnsi"), "Aptos")
normal.font.size = Pt(10.5)
normal.font.color.rgb = RGBColor.from_string(TEXT)
title_style_p_pr = styles["Title"]._element.get_or_add_pPr()
title_style_border = title_style_p_pr.find(qn("w:pBdr"))
if title_style_border is not None:
    title_style_p_pr.remove(title_style_border)

for sec in doc.sections:
    header = sec.header
    hp = header.paragraphs[0]
    hp.alignment = WD_ALIGN_PARAGRAPH.LEFT
    hr = hp.add_run("Sistemas Multiagentes  |  Práctica 07")
    set_run_font(hr, size=8.5, bold=True, color=MUTED)
    fp = sec.footer.paragraphs[0]
    add_page_number(fp)

title = doc.add_paragraph(style="Title")
title.alignment = WD_ALIGN_PARAGRAPH.LEFT
title.paragraph_format.space_before = Pt(14)
title.paragraph_format.space_after = Pt(5)
title_run = title.add_run("Evaluación de NetLogo con Wolf Sheep Predation")
set_run_font(title_run, size=23, bold=True, color="000000")
clear_paragraph_borders(title)

subtitle = doc.add_paragraph()
subtitle.paragraph_format.space_after = Pt(18)
sub_run = subtitle.add_run("Reporte individual de análisis")
set_run_font(sub_run, size=13, color=BLUE)

add_label_value(doc, "Nombre: ", "Mariana Flores López")
add_label_value(doc, "Asignatura: ", "Sistemas Multiagentes")
add_label_value(doc, "Fecha: ", "25 de noviembre de 2026")

add_heading(doc, "Introducción")
add_body(
    doc,
    "El objetivo de esta práctica fue evaluar la facilidad de uso de NetLogo y reconocer cómo su interfaz permite observar un sistema multiagente. Exploré el modelo Wolf Sheep Predation de la biblioteca de modelos, en la categoría Sample Models/Biology. El modelo representa un ecosistema depredador-presa en el que ovejas y lobos se desplazan como agentes autónomos; los lobos consumen ovejas para recuperar energía y ambas especies pueden reproducirse. De la suma de estas acciones locales surgen cambios colectivos en las poblaciones.",
)
add_body(
    doc,
    "Utilicé la configuración inicial de la variante sheep-wolves. Presioné setup para crear 100 ovejas y 50 lobos, inicié la ejecución con go y volví a presionar go para detenerla en el tick 105. En ese momento había 207 ovejas y 343 lobos. La vista y la gráfica permitieron observar que el crecimiento de los lobos ocurrió después del aumento de las ovejas y coincidió con el descenso posterior de estas últimas.",
)

add_heading(doc, "Datos de la ejecución")
summary = doc.add_table(rows=1, cols=2)
summary.autofit = False
summary.alignment = WD_ALIGN_PARAGRAPH.CENTER
set_repeat_table_header(summary.rows[0])
summary.rows[0].cells[0].text = "Dato"
summary.rows[0].cells[1].text = "Valor observado"
for idx, cell in enumerate(summary.rows[0].cells):
    set_width(cell, 2.4 if idx == 0 else 4.7)
    set_cell_shading(cell, BLUE)
    set_cell_borders(cell)
    set_cell_margins(cell)
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    for p in cell.paragraphs:
        for run in p.runs:
            set_run_font(run, size=9.5, bold=True, color="FFFFFF")

summary_rows = [
    ("Versión del modelo", "sheep-wolves"),
    ("Población inicial", "100 ovejas y 50 lobos"),
    ("Momento de la captura", "tick 105"),
    ("Población en la captura", "207 ovejas y 343 lobos"),
]
for i, (label, value) in enumerate(summary_rows):
    cells = summary.add_row().cells
    cells[0].text = label
    cells[1].text = value
    for j, cell in enumerate(cells):
        set_width(cell, 2.4 if j == 0 else 4.7)
        set_cell_shading(cell, "FFFFFF" if i % 2 == 0 else PALE_BLUE)
        set_cell_borders(cell)
        set_cell_margins(cell)
        cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
        for p in cell.paragraphs:
            for run in p.runs:
                set_run_font(run, size=9.5, bold=(j == 0), color=TEXT)

doc.add_page_break()
add_heading(doc, "Captura comentada de la simulación")
add_body(
    doc,
    "La Figura 1 muestra la simulación detenida. Las anotaciones identifican los rasgos visuales usados para distinguir los agentes y el entorno, además del valor de los monitores y la tendencia de la gráfica.",
    space_after=8,
)
picture_p = doc.add_paragraph()
picture_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
picture_p.paragraph_format.keep_with_next = True
inline_picture = picture_p.add_run().add_picture(str(IMAGE), width=Inches(7.15))
inline_picture._inline.docPr.set(
    "descr",
    "Captura comentada de Wolf Sheep Predation en NetLogo Web: ovejas blancas, lobos negros, entorno verde y gráfica con 207 ovejas y 343 lobos en el tick 105.",
)
inline_picture._inline.docPr.set("title", "Captura comentada de la simulación")

caption = doc.add_paragraph()
caption.alignment = WD_ALIGN_PARAGRAPH.CENTER
caption.paragraph_format.space_before = Pt(3)
caption.paragraph_format.space_after = Pt(8)
caption.paragraph_format.keep_together = True
cap_run = caption.add_run(
    "Figura 1. Wolf Sheep Predation pausado en el tick 105. Las ovejas se muestran en blanco, los lobos en negro y los parches verdes forman el espacio de la simulación."
)
set_run_font(cap_run, size=9, italic=True, color=MUTED)

add_body(
    doc,
    "En esta variante el monitor de grass aparece como N/A: los parches verdes funcionan como fondo espacial, pero el pasto no se modela como un recurso dinámico. La línea naranja corresponde a las ovejas y la línea negra a los lobos. La caída de la línea naranja después de su máximo y el ascenso retrasado de la línea negra permiten reconocer la relación depredador-presa.",
    keep=True,
)

doc.add_page_break()
add_heading(doc, "Cuadro de análisis de los criterios de evaluación")
intro = doc.add_paragraph()
intro.paragraph_format.space_after = Pt(7)
intro_run = intro.add_run(
    "Cada fila relaciona una observación de la ejecución con una valoración personal del recurso de NetLogo evaluado."
)
set_run_font(intro_run, size=9.5, color=MUTED)

analysis = doc.add_table(rows=1, cols=3)
analysis.autofit = False
analysis.alignment = WD_ALIGN_PARAGRAPH.CENTER
header = analysis.rows[0]
set_repeat_table_header(header)
headers = ["Criterio", "Observación o evidencia", "Valoración personal"]
widths = [1.45, 3.35, 2.30]
for i, (cell, text) in enumerate(zip(header.cells, headers)):
    cell.text = text
    set_width(cell, widths[i])
    set_cell_shading(cell, BLUE)
    set_cell_borders(cell)
    set_cell_margins(cell, top=120, start=110, bottom=120, end=110)
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    for p in cell.paragraphs:
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for run in p.runs:
            set_run_font(run, size=9, bold=True, color="FFFFFF")

rows = [
    (
        "1. Facilidad de acceso y puesta en marcha\n10 %",
        "Abrí NetLogo Web y, desde Search the Models Library, localicé Sample Models/Biology/Wolf Sheep Predation. Leí Model Info, presioné setup y después go. El paso más claro fue setup, porque al pulsarlo aparecieron exactamente 100 ovejas y 50 lobos en los monitores. Lo que requirió orientación fue comprender que go funciona como interruptor: el mismo botón inicia y pausa la ejecución.",
        "Considero sencillo el acceso porque la biblioteca agrupa los modelos por tema y el nombre coincide con el solicitado. La ruta es breve y la respuesta inmediata de los monitores confirma que el modelo quedó inicializado correctamente. La única dificultad menor fue reconocer el comportamiento de alternancia del botón go.",
    ),
    (
        "2. Claridad de los controles\n15 %",
        "Identifiqué setup para inicializar o reiniciar, go para iniciar y detener, y los deslizadores para cambiar parámetros. Elegí initial-number-sheep: su valor visible era 100 y la etiqueta comunica que determina el número inicial de ovejas. Al volver a pulsar setup, cualquier ejecución anterior se reinicia con los valores actuales de los controles.",
        "Los controles son claros porque combinan nombres descriptivos, valores numéricos visibles y una respuesta observable. El parámetro initial-number-sheep se entiende sin consultar el código, y Model Info explica el significado de los parámetros. Sería todavía más intuitivo si go mostrara explícitamente las palabras iniciar y pausar según su estado.",
    ),
    (
        "3. Visualización de agentes y entorno\n20 %",
        "En la Figura 1 distinguí las ovejas por su silueta blanca y los lobos por su silueta negra. Ambos se desplazan sobre una cuadrícula de parches verdes. Las flechas de la captura señalan cada elemento. En la variante sheep-wolves, el monitor grass indica N/A, por lo que el verde identifica el espacio, no un recurso de pasto que esté creciendo.",
        "La codificación por forma y contraste permite identificar las especies incluso cuando hay muchos agentes. La captura sustenta que el entorno y las dos poblaciones se reconocen de inmediato. La separación visual también facilita seguir zonas donde los lobos coinciden con grupos de ovejas.",
    ),
    (
        "4. Observación de comportamientos e interacciones\n20 %",
        "Durante la ejecución vi que los animales cambiaban continuamente de posición. Al avanzar la simulación, varias siluetas negras coincidían con ovejas blancas y estas desaparecían de la vista; ese detalle permitió reconocer episodios de depredación. Hacia el tick 75 las ovejas estaban cerca de su máximo, pero después aumentaron los lobos y en el tick 105 las ovejas habían bajado a 207 mientras los lobos llegaron a 343.",
        "La animación hace visibles interacciones que el código describe de forma abstracta. No se observa una persecución dirigida, sino movimiento local y encuentros; aun así, la desaparición de ovejas y el incremento posterior de lobos muestran el efecto acumulado de comer, gastar energía y reproducirse.",
    ),
    (
        "5. Seguimiento de la simulación\n20 %",
        "La gráfica populations representa el número de agentes a través del tiempo: naranja para sheep y negro para wolves. Los monitores muestran los valores exactos. La ejecución comenzó con 100 ovejas y 50 lobos; la línea naranja subió hasta cerca de 400 y luego descendió a 207, mientras la línea negra aumentó con retraso hasta 343 en el tick 105.",
        "La combinación de gráfica y monitores es útil: la gráfica muestra la tendencia y el desfase entre poblaciones, mientras los contadores aportan precisión. Esta evidencia permite describir un cambio concreto y no solo afirmar que las poblaciones fluctúan.",
    ),
    (
        "6. Utilidad para el aprendizaje\n15 %",
        "El concepto comprendido fue la emergencia en un sistema multiagente: cada animal aplica reglas locales de movimiento, alimentación, pérdida de energía y reproducción, pero el resultado global es una oscilación poblacional. En mi ejecución, el aumento previo de ovejas proporcionó más encuentros de alimentación y fue seguido por el aumento de lobos y la caída de ovejas.",
        "La vista sincronizada con la gráfica y los monitores fue el recurso que más me ayudó. Pude relacionar acciones individuales con un patrón colectivo sin calcularlo manualmente. Esto muestra que la dinámica global no está programada como una curva fija, sino que emerge de las decisiones y encuentros de muchos agentes.",
    ),
]

for r_idx, row_data in enumerate(rows):
    row = analysis.add_row()
    prevent_row_split(row)
    for c_idx, text in enumerate(row_data):
        cell = row.cells[c_idx]
        cell.text = text
        set_width(cell, widths[c_idx])
        set_cell_shading(cell, "FFFFFF" if r_idx % 2 == 0 else PALE_BLUE)
        set_cell_borders(cell)
        set_cell_margins(cell, top=120, start=110, bottom=120, end=110)
        cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
        for p in cell.paragraphs:
            p.alignment = WD_ALIGN_PARAGRAPH.LEFT
            p.paragraph_format.line_spacing = 1.02
            p.paragraph_format.space_after = Pt(0)
            for run in p.runs:
                set_run_font(run, size=8.45, bold=(c_idx == 0), color=TEXT)

doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)
add_heading(doc, "Conclusiones")
add_body(
    doc,
    "NetLogo me resultó sencillo de utilizar porque el flujo de trabajo es visible y breve: seleccionar el modelo, revisar su información, inicializar con setup, ejecutar con go y consultar la vista, la gráfica y los monitores. La correspondencia entre las etiquetas y los resultados redujo la necesidad de aprender comandos. La principal precaución fue entender que go se vuelve a pulsar para pausar y que setup reinicia el estado de la simulación.",
)
add_body(
    doc,
    "El recurso más útil fue la presentación simultánea de agentes, gráfica y contadores. La vista mostró los encuentros locales entre ovejas y lobos; la gráfica reveló el retraso entre el crecimiento de ambas poblaciones; y los monitores permitieron registrar el cambio exacto de 100 a 207 ovejas y de 50 a 343 lobos al llegar al tick 105. Esta integración me ayudó a comprender la emergencia: reglas simples aplicadas por muchos agentes producen un comportamiento global cambiante que no puede atribuirse a un solo individuo.",
)
add_body(
    doc,
    "En conjunto, el modelo funciona como un laboratorio visual para analizar retroalimentación depredador-presa. El crecimiento de las ovejas aumenta las oportunidades de alimentación de los lobos; el incremento de los lobos eleva la depredación y reduce las ovejas; después, la menor disponibilidad de presas limita a los depredadores. NetLogo permite reconocer este ciclo mediante observación directa y relacionar las decisiones locales con la evolución del sistema completo.",
)

source = doc.add_paragraph()
source.paragraph_format.space_before = Pt(10)
source.paragraph_format.space_after = Pt(0)
sr1 = source.add_run("Fuente del modelo: ")
set_run_font(sr1, size=8.5, bold=True, color=MUTED)
sr2 = source.add_run("NetLogo Models Library, Wolf Sheep Predation, Uri Wilensky (1997).")
set_run_font(sr2, size=8.5, color=MUTED)

doc.core_properties.title = "Evaluación de NetLogo con Wolf Sheep Predation"
doc.core_properties.subject = "Práctica 07 de Sistemas Multiagentes"
doc.core_properties.author = "Mariana Flores López"
doc.core_properties.keywords = "NetLogo, Wolf Sheep Predation, sistemas multiagentes, reporte"
doc.save(OUTPUT)
print(OUTPUT)
