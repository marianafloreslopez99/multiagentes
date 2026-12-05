from pathlib import Path

from docx import Document
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.opc.constants import RELATIONSHIP_TYPE as RT
from docx.shared import Inches, Pt, RGBColor


ROOT = Path(r"C:\Users\flore\Downloads\Multiagentes\Multiagentes-main")
OUT_DIR = ROOT / "Practica08"
OUT_DIR.mkdir(parents=True, exist_ok=True)
IMAGE = OUT_DIR / "captura_gama_anotada.png"
OUTPUT = OUT_DIR / "Practica_08_Evaluacion_de_GAMA_Mariana_Flores_Lopez.docx"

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
    tc_pr = cell._tc.get_or_add_tcPr()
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


def add_hyperlink(paragraph, text, url, size=8.5):
    rel_id = paragraph.part.relate_to(url, RT.HYPERLINK, is_external=True)
    hyperlink = OxmlElement("w:hyperlink")
    hyperlink.set(qn("r:id"), rel_id)
    run = OxmlElement("w:r")
    run_pr = OxmlElement("w:rPr")
    color = OxmlElement("w:color")
    color.set(qn("w:val"), MID_BLUE)
    underline = OxmlElement("w:u")
    underline.set(qn("w:val"), "single")
    run_pr.append(color)
    run_pr.append(underline)
    run.append(run_pr)
    text_node = OxmlElement("w:t")
    text_node.text = text
    run.append(text_node)
    hyperlink.append(run)
    paragraph._p.append(hyperlink)
    return hyperlink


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
    hp = sec.header.paragraphs[0]
    hp.alignment = WD_ALIGN_PARAGRAPH.LEFT
    hr = hp.add_run("Sistemas Multiagentes, Práctica 08")
    set_run_font(hr, size=8.5, bold=True, color=MUTED)
    add_page_number(sec.footer.paragraphs[0])

title = doc.add_paragraph(style="Title")
title.alignment = WD_ALIGN_PARAGRAPH.LEFT
title.paragraph_format.space_before = Pt(14)
title.paragraph_format.space_after = Pt(5)
title_run = title.add_run("Evaluación de GAMA con Predator/Prey")
set_run_font(title_run, size=23, bold=True, color="000000")
clear_paragraph_borders(title)

subtitle = doc.add_paragraph()
subtitle.paragraph_format.space_after = Pt(18)
sub_run = subtitle.add_run("Reporte individual de análisis")
set_run_font(sub_run, size=13, color=BLUE)

add_label_value(doc, "Nombre: ", "Mariana Flores López")
add_label_value(doc, "Asignatura: ", "Sistemas Multiagentes")
add_label_value(doc, "Fecha: ", "2 de diciembre de 2026")

add_heading(doc, "Introducción")
add_body(
    doc,
    "El objetivo de esta práctica fue evaluar GAMA como plataforma de simulación orientada a agentes, con atención a su facilidad de uso, sus recursos de visualización y las herramientas que permiten seguir la dinámica de un sistema. Ejecuté el experimento gráfico prey_predator del Modelo 13, localizado en Library Models/Tutorials/Predator Prey/Models. Este modelo integra las etapas del tutorial y representa un ecosistema formado por presas, depredadores y celdas de vegetación.",
)
add_body(
    doc,
    "Las presas se desplazan entre celdas y consumen vegetación; los depredadores se alimentan de las presas. Ambos tipos de agentes gastan energía, pueden morir y eventualmente reproducirse, mientras la vegetación se regenera. Por ello, el comportamiento global de las poblaciones surge de encuentros y decisiones locales. La documentación oficial de GAMA describe precisamente estas tres entidades y presenta el Modelo 13 como la última etapa incremental del tutorial.",
)
add_body(
    doc,
    "Usé la configuración inicial: 200 presas y 20 depredadores. Reinicié el experimento con Reload, lo ejecuté con Run/Pause y lo pausé alrededor del ciclo 72 para obtener la evidencia visual. Después continué la observación hasta el ciclo 150. La gráfica mostró que las presas descendieron desde 200 hasta unas decenas y que la población de depredadores terminó cerca de cero; al mismo tiempo, las distribuciones de energía y la vista espacial se actualizaron con cada ciclo.",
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
    ("Modelo y experimento", "Model 13.gaml, prey_predator"),
    ("Configuración inicial", "200 presas y 20 depredadores"),
    ("Momento de la captura", "Ciclo 72, aproximadamente"),
    ("Observación extendida", "Ciclo 150: presas en unas decenas y depredadores cerca de cero"),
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
    "La Figura 1 muestra la simulación pausada alrededor del ciclo 72. Las anotaciones señalan los rasgos visuales que permitieron distinguir los agentes y el entorno, además del recurso usado para seguir la evolución conjunta de las poblaciones.",
    space_after=8,
)
picture_p = doc.add_paragraph()
picture_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
picture_p.paragraph_format.keep_with_next = True
inline_picture = picture_p.add_run().add_picture(str(IMAGE), width=Inches(7.15))
inline_picture._inline.docPr.set(
    "descr",
    "Captura comentada del experimento prey_predator de GAMA: presas azules, depredadores rojos, cuadrícula verde de vegetación y gráfica Species evolution alrededor del ciclo 72.",
)
inline_picture._inline.docPr.set("title", "Captura comentada de GAMA")

caption = doc.add_paragraph()
caption.alignment = WD_ALIGN_PARAGRAPH.CENTER
caption.paragraph_format.space_before = Pt(3)
caption.paragraph_format.space_after = Pt(8)
caption.paragraph_format.keep_together = True
cap_run = caption.add_run(
    "Figura 1. Experimento prey_predator pausado alrededor del ciclo 72. Las presas se muestran en azul, los depredadores en rojo y la cantidad de alimento se expresa mediante la intensidad verde de cada celda."
)
set_run_font(cap_run, size=9, italic=True, color=MUTED)

add_body(
    doc,
    "En main_display se observa la posición de los agentes sobre la cuadrícula. info_display añade valores sobre las celdas y los agentes, mientras Population_information reúne la gráfica Species evolution y los histogramas de energía. La línea azul parte de 200 presas y cae por debajo de 50 hacia el momento de la captura; la línea roja permanece en una escala mucho menor y también desciende. Esta combinación permitió relacionar lo que ocurría en el espacio con el cambio agregado de las poblaciones.",
    keep=True,
)

doc.add_page_break()
add_heading(doc, "Cuadro de análisis de los criterios de evaluación")
intro = doc.add_paragraph()
intro.paragraph_format.space_after = Pt(7)
intro_run = intro.add_run(
    "Cada fila vincula una observación de la ejecución con una valoración personal de GAMA."
)
set_run_font(intro_run, size=9.5, color=MUTED)

analysis = doc.add_table(rows=1, cols=3)
analysis.autofit = False
analysis.alignment = WD_ALIGN_PARAGRAPH.CENTER
header = analysis.rows[0]
set_repeat_table_header(header)
headers = ["Criterio", "Observación o evidencia", "Valoración personal"]
widths = [1.45, 3.35, 2.30]
for i, (cell, heading_text) in enumerate(zip(header.cells, headers)):
    cell.text = heading_text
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
        "En Library Models abrí Tutorials/Predator Prey/Models/Model 13.gaml, seleccioné el experimento gráfico prey_predator y entré a su perspectiva de simulación. Reinicié con Reload y comencé con Run/Pause. El paso más claro fue identificar el experimento por su nombre; lo que requirió más atención fue distinguir la perspectiva de modelado de la perspectiva de ejecución.",
        "El acceso es razonablemente sencillo porque el modelo está incluido y la biblioteca reproduce la ruta indicada en la actividad. Sin embargo, la interfaz contiene varias perspectivas, pestañas e iconos, por lo que la primera puesta en marcha exige más orientación que en una herramienta con una sola ventana.",
    ),
    (
        "2. Claridad de los controles\n15 %",
        "Identifiqué Run/Pause (Ctrl+P), Step (Ctrl+Shift+P), Reload (Ctrl+R) y el control para sincronizar el experimento con las salidas. Los parámetros están agrupados en Prey y Predator. Por ejemplo, Initial number of preys mostraba 200 y comunicaba de forma directa la población inicial; Initial number of predators mostraba 20.",
        "Las etiquetas de los parámetros son claras y los grupos reducen el desorden. Los controles principales funcionan bien, pero dependen de iconos; la ayuda emergente y los atajos aclaran su función. Considero útil que Reload reinicie el estado sin modificar la configuración seleccionada y que Step permita inspeccionar cambios ciclo por ciclo.",
    ),
    (
        "3. Visualización de agentes y entorno\n20 %",
        "En la Figura 1 distinguí las presas como puntos azules, los depredadores como marcas rojas y la vegetación como una cuadrícula cuyo verde más intenso indica más alimento. main_display ofrece una vista limpia; info_display superpone información adicional. Las flechas de la captura comentada señalan los cuatro elementos relevantes.",
        "La codificación por color y la cuadrícula facilitan reconocer agentes y recurso espacial aun con muchos elementos. Tener dos vistas simultáneas es una ventaja: puedo alternar entre una representación limpia y otra informativa. Como limitación, los agentes son pequeños y algunas etiquetas de info_display se superponen cuando la densidad aumenta.",
    ),
    (
        "4. Observación de comportamientos e interacciones\n20 %",
        "Al ejecutar el modelo vi desplazamientos de presas y depredadores entre celdas. En ciclos sucesivos, algunas marcas rojas coincidieron con puntos azules y estos dejaron de aparecer, detalle que permitió reconocer episodios de depredación. También observé presas concentradas en zonas verdes; hacia el ciclo 72 quedaban muchas menos que las 200 iniciales y al ciclo 150 los depredadores estaban cerca de desaparecer.",
        "La animación permite inferir alimentación, desplazamiento y muerte a partir de cambios visibles, no solo de reglas escritas. El episodio concreto y la caída paralela en la gráfica muestran cómo encuentros locales producen consecuencias poblacionales. La velocidad alta puede ocultar eventos individuales, por lo que pausar o avanzar por pasos resulta esencial.",
    ),
    (
        "5. Seguimiento de la simulación\n20 %",
        "Population_information incluye Species evolution: azul para number_of_preys y rojo para number_of_predator. La línea azul comenzó en 200 y cayó por debajo de 50 alrededor del ciclo 72; al prolongar la ejecución hasta 150 se mantuvo en unas decenas, mientras la línea roja llegó cerca de cero. Los histogramas Prey Energy Distribution y Predator Energy Distribution mostraron cómo se repartía la energía de cada especie.",
        "El seguimiento es uno de los puntos fuertes de GAMA porque combina tendencia temporal, distribución de energía y vista espacial en la misma perspectiva. La gráfica aporta la evolución y los histogramas explican el estado interno de las poblaciones. La interfaz es densa, pero la información permite sustentar cambios concretos sin revisar el código GAML.",
    ),
    (
        "6. Utilidad para el aprendizaje\n15 %",
        "El concepto que comprendí mejor fue la emergencia: cada agente se mueve, consume recursos, pierde energía, puede morir y reproducirse, pero ninguna regla individual dibuja la curva global. En mi ejecución, la reducción de presas y la desaparición posterior de depredadores surgieron de muchos encuentros locales; la vista y Species evolution hicieron visible esa relación micro-macro.",
        "GAMA es útil para aprender porque conecta tres niveles: comportamiento individual, distribución espacial y resultado agregado. Los controles de pausa y paso ayudan a revisar causalidad, y las vistas múltiples permiten contrastar evidencias. Frente a NetLogo, ofrece un panel analítico más rico, aunque exige familiarizarse con más recursos de interfaz.",
    ),
]

for r_idx, row_data in enumerate(rows):
    row = analysis.add_row()
    prevent_row_split(row)
    for c_idx, cell_text in enumerate(row_data):
        cell = row.cells[c_idx]
        cell.text = cell_text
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
                set_run_font(run, size=8.35, bold=(c_idx == 0), color=TEXT)

doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)
add_heading(doc, "Conclusiones")
add_body(
    doc,
    "GAMA me resultó utilizable desde la primera ejecución porque el Modelo 13 y el experimento prey_predator ya están incluidos en la biblioteca. El flujo básico fue localizar, recargar, ejecutar, pausar y observar. Lo menos inmediato fue la densidad de la perspectiva de simulación: los controles usan iconos y conviven con parámetros, tres salidas, consola y herramientas de capa. Después de reconocer Run/Pause, Step y Reload, la navegación se volvió consistente.",
)
add_body(
    doc,
    "Los recursos que más me ayudaron fueron main_display, Species evolution y las distribuciones de energía. La vista espacial mostró que las interacciones dependen de la posición y de la disponibilidad de vegetación; la gráfica convirtió esas acciones locales en una tendencia poblacional; y los histogramas permitieron observar el estado energético de cada especie. En conjunto, estos recursos hicieron visible la emergencia de la dinámica depredador-presa sin necesidad de analizar el código GAML.",
)
add_body(
    doc,
    "GAMA y NetLogo comparten una idea central: permiten modificar parámetros, ejecutar o pausar, observar agentes en un espacio y seguir variables mediante gráficas. En Wolf Sheep Predation de NetLogo, la secuencia setup-go y una interfaz compacta hicieron la práctica anterior más inmediata. En GAMA, Reload, Run/Pause y Step cumplen funciones equivalentes, pero la perspectiva separa parámetros y salidas en paneles y ofrece más controles de visualización.",
)
add_body(
    doc,
    "NetLogo tiene como ventaja su menor curva de entrada: los botones, deslizadores, monitores y la gráfica se entienden rápidamente y son adecuados para introducir conceptos. Su limitación, en esta comparación, es una presentación analítica más concentrada. GAMA ofrece como ventajas las vistas simultáneas, las capas, la inspección y los histogramas de energía, recursos útiles para modelos espaciales o análisis más detallados; a cambio, su interfaz puede sentirse saturada y requiere aprender la lógica de perspectivas e iconos.",
)
add_body(
    doc,
    "Por tanto, no considero que una plataforma sea mejor en términos absolutos. Elegiría NetLogo para una demostración rápida o una primera aproximación didáctica, y GAMA cuando necesitara observar varias representaciones, analizar estados internos o trabajar con una simulación espacial más rica. Ambas permitieron comprender que el patrón colectivo no está fijado de antemano: emerge de las reglas y encuentros de los agentes.",
)

source = doc.add_paragraph()
source.paragraph_format.space_before = Pt(10)
source.paragraph_format.space_after = Pt(0)
sr1 = source.add_run("Fuente de apoyo: ")
set_run_font(sr1, size=8.5, bold=True, color=MUTED)
add_hyperlink(source, "GAMA Platform, tutorial oficial Predator Prey (versión 2025-06)", "https://gama-platform.org/wiki/PredatorPrey")
sr2 = source.add_run(". Consulta: 2 de diciembre de 2026.")
set_run_font(sr2, size=8.5, color=MUTED)

doc.core_properties.title = "Evaluación de GAMA con Predator/Prey"
doc.core_properties.subject = "Práctica 08 de Sistemas Multiagentes"
doc.core_properties.author = "Mariana Flores López"
doc.core_properties.keywords = "GAMA, Predator Prey, sistemas multiagentes, reporte"
doc.save(OUTPUT)
print(OUTPUT)
