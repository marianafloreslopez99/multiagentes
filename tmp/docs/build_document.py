from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.section import WD_ORIENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from pathlib import Path

doc = Document()
s = doc.sections[0]
s.orientation = WD_ORIENT.LANDSCAPE
s.page_width, s.page_height = Inches(11.7), Inches(8.3)
s.top_margin = s.bottom_margin = Inches(.55)
s.left_margin = s.right_margin = Inches(.55)
normal = doc.styles['Normal']
normal.font.name = 'Calibri'
normal.font.size = Pt(10)
normal.paragraph_format.space_after = Pt(6)
for name in ['Title', 'Heading 1', 'Heading 2']:
    doc.styles[name].font.name = 'Calibri'
    doc.styles[name].font.color.rgb = RGBColor(0,0,0)
doc.styles['Title'].font.size = Pt(22)
doc.styles['Heading 1'].font.size = Pt(15)

rows = [
['1. Objetivo del agente','Recorrer y limpiar hojas; conservar energía mediante recarga.','Llegar a la moneda asignada y avisar al Jefe.','Generar monedas y coordinar su recolección.','Obtener la cotización de menor precio por producto.','Responder solicitudes y confirmar propuestas aceptadas.'],
['2. Entorno en el que opera','Cuadrícula 15 × 15 con hojas, obstáculos y una estación editable.','Cuadrícula compartida 15 × 15 con obstáculos y monedas.','Mismo escenario y contenedor JADE; de uno a tres trabajadores.','Mercado simulado con GUI, DF y tres proveedores.','Mercado simulado de cotizaciones mediante mensajes ACL.'],
['3. Características principales','Movimiento aleatorio, control por mensajes y batería inicial de 500.','Planeación A*, recorrido por pasos cada 50 ms y reporte de llegada.','Coordinación centralizada; genera tareas cada 5 s si hay libres.','Negociación independiente por producto; espera respuestas hasta 10 s.','Disponibilidad simulada del 80%; precio y entrega aleatorios.'],
['4. Tipo de agente','Reactivo.','Racional.','Racional.','Racional con interacción social.','Reactivo con interacción social.'],
['5. Justificación del tipo','Aplica reglas de batería y celda; no calcula rutas ni compara planes.','Calcula una ruta hacia un objetivo usando costos y obstáculos.','Compara trabajadores libres y elige al más cercano.','Compara ofertas por precio y, en empate, tiempo de entrega.','Responde a eventos del protocolo; no optimiza ganancias ni negocia precios.'],
['6. Percepciones e información de entrada','Celda actual y candidata; estación; órdenes start, continue, stop y pause.','Mensaje coin(x,y), remitente y matriz del escenario.','Matriz; mensajes moving, picked y position de trabajadores.','Solicitudes de GUI; proveedores descubiertos; propuestas y rechazos.','CFP con producto y cantidad; aceptación o rechazo de su propuesta.'],
['7. Estado interno e información utilizada','Posición, energía y bandera moving; consulta coordenadas de estación.','Posición, destino, ruta, índice del recorrido, moving y AID del Jefe.','Posiciones registradas, lista de libres, busy y contador de monedas.','Solicitud y respuestas de cada negociación; mejor precio, tiempo y oferta.','Solicitud y propuesta del intercambio; identidad, generador aleatorio y estado del protocolo.'],
['8. Forma de decisión','Dirección al azar; con energía <150 y estación, 70% de sesgo hacia ella. Valida destino.','A* con f=g+h, costo por paso 1 y heurística Manhattan.','Mínima distancia Manhattan entre libres; desempata al azar.','Menor precio; menor entrega si el precio empata. Acepta una oferta válida.','Sortea disponibilidad; si existe, genera precio [50,400) y entrega de 1 a 5.'],
['9. Acciones que realiza','Se mueve, descuenta energía, oculta hojas visualmente, recarga y pausa.','Recorre ruta, actualiza GUI y envía moving y picked.','Crea trabajadores, coloca monedas, asigna coin y libera al recibir picked.','Busca proveedores, envía CFP, acepta/rechaza ofertas y muestra ganador.','Se registra en DF; envía PROPOSE o REFUSE, luego INFORM al aceptar.'],
['10. Modelo de percepción y acción','Reactivo con estado: posición, batería y ejecución condicionan las reglas.','Basado en objetivos: planea cómo llegar a las coordenadas recibidas.','Basado en objetivos: distribuye tareas usando cercanía como criterio.','Basado en utilidad: ordena ofertas por preferencia de precio y entrega.','Reactivo con estado: responde al evento y fase de Contract Net.'],
['11. Interacción con otros agentes','Recibe órdenes ACL de un emisor externo; no coordina limpieza con pares.','Coopera con el Jefe: recibe tareas e informa inicio y llegada.','Coordina trabajadores con asignaciones y reportes ACL.','Solicita propuestas y selecciona entre proveedores mediante Contract Net.','Publica servicio en DF y participa en intercambios con Shopper.'],
['12. Tecnología o mecanismo relevante','Java, JADE, CyclicBehaviour, TickerBehaviour y Swing.','Java, JADE, A*, cola de prioridad y Swing.','JADE, ACL INFORM, creación de agentes y Sniffer.','DFService, O2A, ContractNetInitiator y objetos Serializable.','DFService, ContractNetResponder, ACL y simulación aleatoria.']
]
headers = ['Criterio','Aspiradora\nPráctica 1','Trabajador\nPráctica 2','Jefe\nPráctica 2','Shopper\nPráctica 3','Proveedor\nPráctica 3']
def table(data):
    t=doc.add_table(rows=1, cols=6)
    t.style='Table Grid'
    t.autofit=False
    widths=[1.45,1.78,1.78,1.78,1.78,1.78]
    for c,h,w in zip(t.rows[0].cells,headers,widths):
        c.text=h; c.width=Inches(w)
        shade=OxmlElement('w:shd');shade.set(qn('w:fill'),'E8EDF2');c._tc.get_or_add_tcPr().append(shade)
        for r in c.paragraphs[0].runs:r.bold=True
    repeat=OxmlElement('w:tblHeader');t.rows[0]._tr.get_or_add_trPr().append(repeat)
    for row in data:
        cells=t.add_row().cells
        for c,txt,w in zip(cells,row,widths):
            c.text=txt;c.width=Inches(w)
        cells[0].paragraphs[0].runs[0].bold=True
    for row in t.rows:
        nosplit=OxmlElement('w:cantSplit');row._tr.get_or_add_trPr().append(nosplit)
        for c in row.cells:
            for p in c.paragraphs:
                p.paragraph_format.space_after=Pt(4)
                p.paragraph_format.space_before=Pt(3)
                for r in p.runs:r.font.size=Pt(9)

doc.add_paragraph('Caracterización comparativa de los agentes desarrollados', 'Title')
doc.add_paragraph('Tarea 2 1', 'Subtitle')
doc.add_paragraph('Las prácticas muestran una progresión desde reglas locales con memoria de estado hasta planeación, coordinación y selección de propuestas. La comunicación social no implica por sí sola una decisión racional: Shopper compara alternativas, mientras que Proveedor responde con reglas y valores simulados.')
doc.add_paragraph('Matriz comparativa criterios 1 a 6','Heading 1')
table(rows[:6])
doc.add_page_break()
doc.add_paragraph('Matriz comparativa criterios 7 a 12','Heading 1')
table(rows[6:])
doc.add_page_break()
doc.add_paragraph('Reflexión sobre las tres prácticas','Heading 1')
questions=[
('1 Qué diferencias se observan en la forma de decidir', 'La Aspiradora decide mediante reglas sobre la energía y la celda, combinadas con movimiento aleatorio. Su regreso a la estación es un sesgo de dirección, por lo que no garantiza encontrar un camino alrededor de obstáculos. En la práctica 2, el Trabajador calcula una ruta con A* hacia una moneda concreta, mientras que el Jefe compara la distancia Manhattan de los trabajadores disponibles para asignarla. En la práctica 3, Shopper decide con información recibida de otros agentes y ordena las propuestas por precio y tiempo de entrega. Proveedor, aunque es social, no realiza esa comparación: simula existencia y cotización y responde según la fase del protocolo.'),
('2 Qué elementos de la arquitectura adquieren relevancia', 'El estado interno permite recordar posición, energía y ejecución en la práctica 1. La práctica 2 añade representación del entorno, objetivos, rutas y registro de disponibilidad para coordinar tareas. La práctica 3 necesita descubrimiento de servicios, solicitudes identificadas, mensajes estructurados, manejo de respuestas y plazos del protocolo. Conforme aumenta la complejidad, también cobra relevancia recuperar fallos: una tarea sin ruta debería liberar al trabajador, un cambio de obstáculos debería permitir recalcular y una negociación debería distinguir selección de oferta de cumplimiento efectivo.'),
('3 Cómo cambia la interacción entre agentes', 'En la práctica 1, la interacción programada se limita a recibir órdenes de inicio o pausa; no hay reparto de limpieza entre aspiradoras. En la práctica 2 aparece cooperación jerárquica: el Jefe asigna y los trabajadores notifican movimiento y llegada. En la práctica 3 se emplea un directorio para localizar proveedores y un protocolo de propuestas, aceptación, rechazo y confirmación. La interacción pasa de control externo a coordinación de tareas y después a selección competitiva de ofertas. No se implementa regateo ni aprendizaje de negociaciones anteriores.')]
for h,p in questions:
    doc.add_paragraph(h,'Heading 2');doc.add_paragraph(p)
doc.add_paragraph('Precisiones de la implementación','Heading 2')
doc.add_paragraph('En Zoomba, las hojas se ocultan en la interfaz al pasar, pero su valor 3 permanece en la matriz y puede volver a consumir energía. En Racionales, picked indica llegada; el valor 2 de la moneda tampoco se elimina de la matriz. El Trabajador no recalcula obstáculos nuevos durante el recorrido y envía moving aun cuando no encontró ruta. El Jefe usa distancia Manhattan, no el costo real de A*, y su condición nCoins > 20 permite generar la moneda 21. En Commerce, la cantidad viaja en la solicitud pero no determina precio ni existencias; INFORM confirma aceptación sin ejecutar una compra, pago o entrega real. Ningún agente implementa aprendizaje.')
doc.add_paragraph('Fuentes de la implementación','Heading 2')
doc.add_paragraph('Práctica 1: zoomba/Zumba/src/zumba/Aspiradora.java y Escenario.java. Práctica 2: racionales/Cumbia/src/cumbia/Worker.java, Boss.java, AStar.java y Escenario.java. Práctica 3: Commerce/src/comercio/Shopper.java, Proveedor.java, Comercio.java, ShopperGUI.java, SolicitudCotizacion.java y Cotizacion.java. Consigna: Tarea 2.1.docx.pdf.')
out=Path('output/docx/Tarea_2_1_Caracterizacion_de_agentes.docx')
doc.save(out)
print(out.resolve())
