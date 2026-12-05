# Reporte de Práctica 04: Sistema Multiagente de Entregas (Rappi)

---

## ¿De qué trata esta práctica?

En esta práctica desarrollamos una simulación de entregas a domicilio (tipo Rappi) dentro de una ciudad representada en una cuadrícula de 30x30 celdas. En la ciudad hay dos pizzerías (**Pizza Hut** y **Little Caesars**), una base central de motociclistas llamada **Kiosco**, y clientes que van pidiendo pizzas al azar.

El objetivo fue crear un sistema multiagente donde cada participante (la aplicación, las pizzerías, los repartidores y un experto en mapas) funcione de manera autónoma, comunicándose mediante mensajes estandarizados (**FIPA-ACL**) y tomando decisiones mediante subastas (**FIPA Contract Net**). Para que los motociclistas no choquen con edificios o parques, integramos **Prolog** con Java mediante JPL para calcular siempre la ruta más corta usando el algoritmo **A\***.

---

# PARTE 1: DOCUMENTO DE DISEÑO

---

## 1. Identificación de los Agentes

En el sistema participan varios tipos de agentes, cada uno programado como una entidad independiente en la plataforma JADE:

1. **Agente APP (`AgenteAPP`):** Es el cerebro coordinador del sistema. Hace las veces de la aplicación móvil: crea los pedidos que hacen los clientes, le avisa a las pizzerías para que cocinen, organiza las subastas para ver qué repartidor se queda con el viaje y lleva las estadísticas generales.
2. **Agentes Tienda (`AgenteShop`):** Representan los restaurantes donde se preparan las pizzas. Hay dos instancias fijas en el mapa:
   - **Pizza Hut:** Ubicado en la celda `(4, 6)` (noroeste de la ciudad).
   - **Little Caesars:** Ubicado en la celda `(27, 18)` (sureste de la ciudad).
3. **Agentes Motociclistas (`AgenteRappi`):** Son los repartidores. En la simulación lanzamos $N$ motociclistas (por ejemplo 2, 3 o 4). Todos arrancan estacionados en el Kiosco central `(15, 16)`. Cada uno tiene una velocidad propia, evalúa si le conviene tomar un pedido y hace el recorrido celda por celda en la pantalla.
4. **Agente Experto en Rutas (`AgenteExpertoRutas`):** Es el agente que sabe cómo está construida la ciudad. Guarda el mapa con todos los edificios y parques en Prolog (`rutas.pl`). Cuando un repartidor necesita saber cómo llegar de un punto A a un punto B, le pregunta a este agente y este le responde la ruta exacta paso a paso.
5. **Agentes del Sistema JADE (`AMS` y `DF`):** Son agentes propios de la plataforma JADE. El más importante aquí es el **DF (Directory Facilitator)**, que funciona como una especie de "Sección Amarilla": los repartidores y las tiendas se registran ahí al iniciar para que la APP los pueda encontrar y comunicarse con ellos.

---

## 2. Roles de cada Agente en el Flujo de Trabajo

Para entender cómo colaboran, podemos seguir el orden natural en que ocurre un pedido:

- **La APP genera la demanda:** Cada ciertos segundos (por ejemplo entre 3 y 7 segundos), la APP crea un pedido al azar. Decide si la pizza es de Pizza Hut o de Little Caesars, y escoge una celda de la calle donde vive el cliente.
- **La Tienda cocina la pizza:** La APP le manda la orden a la pizzería correspondiente. La tienda simula el tiempo de horneado (por defecto 3 segundos). Cuando la pizza sale del horno, la tienda le avisa a la APP: *"la orden ya está lista para enviarse"*.
- **La APP abre la subasta:** La APP toma la orden lista y les pregunta a los repartidores disponibles: *"¿Quién puede llevar este pedido y cuánto tardaría?"*.
- **Los Repartidores cotizan:** Cada repartidor que esté libre en el kiosco le pide al Experto en Rutas la distancia hacia la pizzería y de la pizzería al cliente. Con esa distancia y su velocidad, calcula su tiempo estimado y le responde a la APP con su propuesta. Si el repartidor ya está en la calle o esperando otro resultado, rechaza la invitación.
- **La APP adjudica al ganador:** La APP revisa todas las propuestas recibidas y escoge al repartidor que ofreció el menor tiempo. Al ganador le dice que tome el pedido y a los demás les avisa que quedaron descartados para que queden libres.
- **El Repartidor entrega y regresa:** El ganador conduce hacia la pizzería, recoge la pizza, va a la casa del cliente a entregarla y finalmente regresa a la base en el Kiosco. Hasta que no pisa el Kiosco de nuevo, no se desocupa. Al llegar, le avisa a la APP que el servicio terminó con éxito.

---

## 3. Estados Internos

### 3.1. Estado Interno Binario del Repartidor (RF-10)

El requerimiento RF-10 pide explícitamente que cada repartidor controle por su cuenta su disponibilidad mediante un estado binario:

- **`DISPONIBLE`:** Significa que el motociclista está físicamente en el Kiosco central `(15, 16)` y no tiene ningún compromiso pendiente. Es el único estado en el que puede recibir invitaciones a subastas y enviar propuestas.
- **`OCUPADO`:** El motociclista pasa a este estado en el momento exacto en que envía una propuesta a la APP (para apartarse temporalmente y no comprometerse con dos pedidos al mismo tiempo). Se mantiene ocupado mientras espera la respuesta de la APP y, si gana, durante todo el viaje de ida a la tienda, entrega al cliente y regreso al Kiosco. Vuelve a estar `DISPONIBLE` **únicamente cuando regresa a la base central**.

### 3.2. Fases de Viaje del Repartidor

Para poder mover a los repartidores en la interfaz gráfica y ordenar su comportamiento en código, el repartidor pasa por estas 5 fases:

1. **`EN_KIOSCO`:** Está estacionado en reposo en la base `(15, 16)`. Su estado es `DISPONIBLE`.
2. **`OFERTANDO`:** Recibió una invitación, calculó su ruta y mandó su tiempo estimado. Está esperando a que la APP decida quién ganó. Su estado ya es `OCUPADO` para que nadie más lo interrumpa.
3. **`RECOGIENDO`:** Ganó la subasta y va en camino desde el Kiosco hacia la pizzería (Pizza Hut o Little Caesars). Sigue `OCUPADO`.
4. **`ENTREGANDO`:** Ya tiene la pizza en su mochila y se desplaza desde la pizzería hacia la casa del cliente. Sigue `OCUPADO`.
5. **`REGRESANDO`:** Ya entregó la pizza y va de regreso desde la casa del cliente hacia el Kiosco. Sigue `OCUPADO`. En cuanto su posición vuelve a ser `(15, 16)`, pasa a `EN_KIOSCO` y cambia su estado a `DISPONIBLE`.

### 3.3. Estados del Pedido

Por su parte, cada orden creada en el sistema atraviesa 4 etapas bien definidas:
- **`EN_PREPARACION`:** La pizza se está cocinando en la tienda.
- **`LISTO`:** Ya salió del horno y está esperando en la cola para ser subastada.
- **`ASIGNADO`:** Ya ganó un repartidor y va en camino por ella.
- **`ENTREGADO`:** El cliente ya recibió su comida y el repartidor volvió a la base.

---

## 4. Mensajes FIPA-ACL (¿Cómo se comunican los agentes?)

En lugar de llamarse directamente entre funciones de Java, los agentes se comunican mandándose cartas digitales bajo el estándar **FIPA-ACL**. Cada mensaje indica qué tipo de acción representa (su *performativa*), el protocolo usado y el contenido:

1. **APP le pide a la Tienda que cocine:**
   - Tipo: `REQUEST`
   - Contenido: `PREPARAR_PEDIDO|PED-001|clienteX,clienteY`
   - Significado: *"Por favor hornea esta pizza para este destino"*.

2. **La Tienda le avisa a la APP que ya está lista:**
   - Tipo: `INFORM`
   - Contenido: `PEDIDO_LISTO|PED-001`
   - Significado: *"La pizza del pedido PED-001 ya está lista para que mandes por ella"*.

3. **La APP convoca a subasta a los Repartidores (Contract Net):**
   - Tipo: `CFP` (Call For Proposal)
   - Protocolo: `fipa-contract-net`
   - Contenido: `PED-001|Pizza Hut|4,6|20,10`
   - Significado: *"Tengo esta orden en Pizza Hut para llevar a (20,10). ¿Quién se apunta y en cuánto tiempo la entrega?"*.

4. **El Repartidor le consulta el camino al Experto en Rutas:**
   - Tipo: `REQUEST`
   - Contenido: `15,16,4,6` (origen X, Y y destino X, Y)
   - Significado: *"Dime el camino más corto de aquí a allá"*.

5. **El Experto en Rutas responde con el camino:**
   - Tipo: `INFORM`
   - Contenido: `21|15,16;15,15;14,15;...` (costo en celdas y la lista de coordenadas).

6. **El Repartidor responde a la subasta:**
   - Si está libre: Manda `PROPOSE` con su tiempo estimado en segundos (ejemplo: `32.50`).
   - Si está ocupado: Manda `REFUSE` con el texto `OCUPADO`.

7. **La APP responde el resultado de la subasta:**
   - Al más rápido: Le manda `ACCEPT_PROPOSAL` con el texto `ADJUDICADO|PED-001`.
   - A los demás: Les manda `REJECT_PROPOSAL` con el texto `RECHAZADO|PED-001`.

8. **El Repartidor reporta fin de entrega:**
   - Tipo: `INFORM`
   - Contenido: `ENTREGADO|PED-001|distanciaTotal|entregasAcumuladas`
   - Significado: *"Ya entregué el pedido, volví al Kiosco y recorrí 57 celdas en total"*.

---

## 5. Reglas de Coordinación y Negociación (Contract Net)

Para que el sistema no se vuelva un caos y trabaje de forma ordenada, se implementaron 5 reglas clave:

1. **No subastar pizzas crudas:** La APP jamás saca a subasta un pedido que todavía se esté cocinando. Solamente cuando la pizzería le manda el mensaje `PEDIDO_LISTO`, el pedido se forma para ser licitado.
2. **Cola de espera ordenada (FIFO):** Los pedidos listos entran en una fila donde se atiende primero al que llegó primero. La APP no abre dos subastas al mismo tiempo; espera a que se resuelva la subasta actual antes de convocar a los repartidores para la siguiente orden. Esto evita que dos pedidos intenten quedarse con el mismo repartidor a la vez.
3. **Reserva preventiva:** En cuanto un repartidor manda su propuesta `PROPOSE`, se bloquea a sí mismo pasando a `OCUPADO`. Si en ese segundo llegara otra petición, dirá que está ocupado, evitando comprometerse doblemente.
4. **Temporizador de seguridad contra bloqueos:** Si por alguna razón la APP se tardara más de 6 segundos en resolver una subasta, el repartidor no se queda trabado esperando eternamente. Tiene un reloj interno que despierta a los 6 segundos y, si no ha recibido respuesta, cancela su reserva y vuelve a quedar `DISPONIBLE`.
5. **Qué pasa cuando toda la flota está ocupada (Backoff):** Si la APP lanza una convocatoria y todos los motociclistas responden `REFUSE` (porque todos andan en la calle entregando), la APP no borra el pedido. Cuenta el intento como una "convocatoria sin adjudicar", espera una pausa de 2.5 segundos y vuelve a intentar la subasta, dándole tiempo a los repartidores de que regresen a la base.

---

## 6. Representación del Tablero y Cómo se Calculan las Rutas

### 6.1. El Mapa de 30x30 y la Imagen Oficial

El entorno se modeló siguiendo pixel a pixel la imagen oficial `mapa.png` (que mide 994x1042 píxeles). La imagen tiene un borde exterior azul numerado del 1 al 30. La cuadrícula de la ciudad se encuentra exactamente en la zona interior:
- En el eje horizontal (X), va del pixel 43 al 984 (ancho de 941 px, lo que da unos 31.4 px por celda).
- En el eje vertical (Y), va del pixel 34 al 1034 (alto de 1000 px, lo que da 33.3 px por celda).
- Gracias a esta calibración, cuando la interfaz gráfica dibuja a los repartidores y las líneas de las rutas, estos quedan exactamente centrados sobre el asfalto blanco de las calles, sin salirse nunca sobre los edificios.

### 6.2. Criterio de Calles vs Obstáculos

De las 900 celdas posibles ($30 \times 30$), el mapa se divide de forma estricta:
- **569 celdas son Obstáculos (Valor '0'):** Son los edificios de casas y comercios (color negro y gris oscuro) y las zonas arboladas de parques y jardines (color verde con árboles). Ni los repartidores pueden cruzarlos, ni los clientes pueden vivir ahí.
- **331 celdas son Calles (Valor '1'):** Es el asfalto por donde circulan las motos. Todas las calles están interconectadas entre sí.
- **Puntos fijos clave:**
  - El Kiosco central está en `(15, 16)`.
  - Pizza Hut está en `(4, 6)`.
  - Little Caesars está en `(27, 18)`.
  - Cuando el sistema genera clientes aleatorios, solo elige celdas pertenecientes a estas 331 celdas de calle.

### 6.3. Búsqueda A* en Prolog

Para encontrar el camino más corto, el Agente Experto en Rutas utiliza Prolog (`rutas.pl`):
- **Movimiento en 4 direcciones:** Las motos solo se mueven arriba, abajo, izquierda y derecha (un paso a la vez). No se permiten diagonales para no "cortar esquinas" atravesando paredes de edificios.
- **Costo unitario:** Cada paso a una celda vecina cuesta exactamente 1 unidad.
- **Heurística Manhattan:** La distancia estimada a la meta se calcula sumando la diferencia horizontal y vertical:
  $$\text{Distancia} = |X_{\text{actual}} - X_{\text{meta}}| + |Y_{\text{actual}} - Y_{\text{meta}}|$$
  Esta fórmula es matemáticamente ideal para tableros cuadriculados porque nunca exagera la distancia real (es admisible) y garantiza que el algoritmo A* encuentre siempre el camino más corto posible sin dar rodeos.

---

## 7. Criterio de Selección de Propuestas

¿Cómo decide la APP quién gana la entrega?

1. **El repartidor cotiza su tiempo:** Cada repartidor tiene una velocidad asignada (por ejemplo, el repartidor 1 va a 1.0 celdas por tick, el repartidor 2 a 1.25, el 3 a 1.5, etc.). Al recibir la convocatoria, consulta con el Experto en Rutas la distancia del Kiosco a la Tienda ($d_1$) y de la Tienda al Cliente ($d_2$). Luego calcula su tiempo estimado:
   $$\text{Tiempo Estimado} = \frac{d_1 + d_2}{\text{Velocidad}}$$
2. **La APP escoge al más rápido:** La APP recibe las ofertas de todos los que estén libres y simplemente se queda con la oferta que tenga el **menor tiempo en segundos**.
3. **Desempate:** Si dos repartidores ofrecieran exactamente el mismo tiempo, se elige al primero que contestó o al que lleve menos pedidos entregados para repartir el trabajo equitativamente.
4. **Notificación:** Al que ofreció el menor tiempo se le manda `ACCEPT_PROPOSAL` y a los que perdieron se les manda `REJECT_PROPOSAL` para que sigan disponibles para futuros pedidos.

---

# PARTE 2: EVIDENCIAS DE VALIDACIÓN

---

## 8. Resultados de los Siete Casos Mínimos

Para comprobar que el sistema funciona correctamente y cumple todos los requerimientos, se ejecutaron y documentaron los 7 casos de prueba mínimos:

---

### Caso 1: Asignación Normal y Ciclo de Vida Completo
- **Qué se probó:** Que un pedido haga todo su recorrido de principio a fin sin fallas con una flota de 3 repartidores libres.
- **Lo que pasó:** Se generó el pedido `PED-001` para Pizza Hut con cliente en `(20, 10)`. La tienda tardó 3 segundos en cocinarlo y avisó que estaba listo. La APP abrió la subasta con los 3 repartidores en el kiosco. Como la distancia era de 41 celdas, cada uno propuso su tiempo según su velocidad (41.0s, 32.8s y 27.3s). Ganó Rappi3 por ser el más veloz. Rappi3 salió del kiosco a Pizza Hut, recogió la pizza, la llevó al cliente, regresó al kiosco y avisó que terminó. Al pisar el kiosco volvió a estar disponible.
- **Resultado:** **SUPERADO.** El flujo completo se ejecutó de forma limpia.

![Captura Caso 1 - Asignación y Ciclo Completo](img/caso1.png)
*Figura 1: Evidencia del Caso 1 mostrando el pedido en estado ENTREGADO (verde) y el motociclista de vuelta en el Kiosco en estado DISPONIBLE.*

---

### Caso 2: Concurrencia de Pedidos y Entregas Simultáneas
- **Qué se probó:** Que el sistema pueda atender varios pedidos al mismo tiempo sin que los repartidores se confundan ni se dupliquen las órdenes.
- **Lo que pasó:** Salieron casi al mismo tiempo dos pedidos: `PED-002` para Little Caesars y `PED-003` para Pizza Hut. El primer pedido lo ganó Rappi2 y se puso en marcha hacia el sureste. Cuando se abrió la subasta del segundo pedido, Rappi2 respondió `REFUSE (OCUPADO)` porque ya iba en camino. La subasta continuó entre Rappi1 y Rappi3, ganando este último. Ambos repartidores estuvieron desplazándose al mismo tiempo por la ciudad en sentidos opuestos sin estorbarse.
- **Resultado:** **SUPERADO.** Concurrencia resuelta sin interferencias.

![Captura Caso 2 - Entregas Concurrentes](img/caso2.png)
*Figura 2: Evidencia del Caso 2 con dos repartidores desplazándose simultáneamente sobre el mapa en trayectorias independientes.*

---

### Caso 3: Saturación de la Flota (Todos Ocupados)
- **Qué se probó:** Qué hace el sistema cuando entran pedidos pero no hay ninguna moto libre disponible.
- **Lo que pasó:** Con solo 2 repartidores en el sistema, ambos estaban en la calle entregando órdenes anteriores cuando salió una pizza lista (`PED-004`). La APP mandó la convocatoria y ambos respondieron `REFUSE (OCUPADO)`. El sistema no tronó ni perdió la orden: la APP sumó 1 al contador de "Convocatorias sin Adjudicar", puso el pedido en espera durante 2.5 segundos y lo volvió a convocar. En cuanto Rappi1 regresó al kiosco y quedó disponible, ganó la nueva subasta y se llevó el pedido.
- **Resultado:** **SUPERADO.** La flota saturada se gestionó mediante backoff elástico sin bloqueos.

![Captura Caso 3 - Saturación y Mensajes REFUSE](img/caso3.png)
*Figura 3: Evidencia del Caso 3 mostrando los mensajes REFUSE en la tabla de protocolo FIPA y el incremento en convocatorias sin adjudicar.*

---

### Caso 4: Selección Competitiva por Velocidad y Distancia
- **Qué se probó:** Que la APP verdaderamente elija al repartidor que ofrece el menor tiempo y descarte a los más lentos.
- **Lo que pasó:** Para una entrega lejana (58 celdas de distancia), cotizaron Rappi1 (velocidad 1.0) con 58.0 segundos y Rappi2 (velocidad 1.35) con 42.96 segundos. La APP comparó los números, seleccionó a Rappi2 y le mandó `ACCEPT_PROPOSAL`. A Rappi1 le mandó `REJECT_PROPOSAL`. Rappi1 canceló su apartado temporal y quedó libre de inmediato.
- **Resultado:** **SUPERADO.** La adjudicación matemática por menor tiempo se ejecutó con precisión.

![Captura Caso 4 - Adjudicación Competitiva](img/caso4.png)
*Figura 4: Evidencia del Caso 4 en el registro FIPA Contract Net mostrando el envío de ACCEPT_PROPOSAL al ganador y REJECT_PROPOSAL al no adjudicado.*

---

### Caso 5: Liberación de Reserva por Caducidad o Rechazo
- **Qué se probó:** Que un repartidor no se quede atrapado en estado ocupado si no gana o si la APP tarda en contestar.
- **Lo que pasó:** Se verificaron dos situaciones. Primero, cuando un repartidor pierde la subasta y recibe el mensaje `REJECT_PROPOSAL`, cancela su reserva y vuelve a quedar `DISPONIBLE` al segundo. Segundo, se probó simular un retraso en la APP de más de 6 segundos: el repartidor activó su reloj de seguridad interno y se liberó solo, regresando a `DISPONIBLE` por su cuenta.
- **Resultado:** **SUPERADO.** Imposibilidad de que ocurran bloqueos permanentes (*deadlocks*).

![Captura Caso 5 - Liberación de Reserva y Estado Disponible](img/caso5.png)
*Figura 5: Evidencia del Caso 5 en la tabla de Motociclistas mostrando la liberación de la reserva y el retorno al estado verde DISPONIBLE.*

---

### Caso 6: Concurrencia entre Establecimientos (Pizza Hut y Little Caesars)
- **Qué se probó:** Que las dos pizzerías trabajen de forma independiente sin que una estorbe a la otra.
- **Lo que pasó:** Entraron pedidos cruzados: uno para Pizza Hut en `(4, 6)` y otro para Little Caesars en `(27, 18)`. Ambas tiendas cocinaron sus pizzas en paralelo en hilos separados. Los repartidores asignados trazaron rutas independientes hacia extremos contrarios de la ciudad, demostrando que no hay dependencias cruzadas entre las tiendas.
- **Resultado:** **SUPERADO.** Desacoplamiento total entre establecimientos.

![Captura Caso 6 - Rutas Opuestas entre Tiendas](img/caso6.png)
*Figura 6: Evidencia del Caso 6 mostrando órdenes activas concurrentes para Pizza Hut (noroeste) y Little Caesars (sureste).*

---

### Caso 7: Conclusión por Fin de Período de Generación (RF-22)
- **Qué se probó:** Que al cumplirse el tiempo de simulación (45 segundos), el sistema deje de crear pedidos nuevos pero no se apague de golpe hasta que entregue todo lo que ya estaba en proceso.
- **Lo que pasó:** Al llegar a los 45 segundos, la APP dejó de generar pedidos nuevos. En ese momento todavía había 2 pedidos en cocina y 1 moto en la calle. El simulador siguió corriendo tranquilamente, horneó las pizzas pendientes, las subastó, las motos las entregaron y volvieron a la base. Cuando el contador de pendientes llegó exactamente a 0, la APP mostró el mensaje de *"Simulación Concluida con Éxito"* y presentó el resumen de métricas.
- **Resultado:** **SUPERADO.** El sistema se vacía por completo de forma armónica antes de cerrar.

![Captura Caso 7 - Diálogo de Simulación Concluida](img/caso7.png)
*Figura 7: Evidencia del Caso 7 mostrando la ventana emergente de Simulación Concluida con Éxito con 0 pedidos pendientes.*

---

## 9. Métricas Comparativas: ¿Qué pasa con N=2 vs N=4 Repartidores?

Para ver el impacto real de tener más o menos repartidores, se corrieron dos simulaciones completas con una duración de 45 segundos de generación de pedidos (entrando un pedido nuevo cada 3 a 6 segundos y con 3 segundos de tiempo de horneado):

### Tabla de Resultados Comparativos

| Métrica de Desempeño | Configuración 1 ($N = 2$ Repartidores) | Configuración 2 ($N = 4$ Repartidores) | ¿Qué nos dice la diferencia? |
| :--- | :---: | :---: | :--- |
| **Cantidad de Motociclistas ($N$)** | **2 repartidores** | **4 repartidores** | El doble de capacidad física instalada. |
| **Pedidos Totales Generados** | 10 pedidos | 11 pedidos | La demanda de clientes fue prácticamente la misma. |
| **Pedidos Entregados en los 45s** | 6 pedidos | 11 pedidos | Con 4 motos se entregó el 100% de las órdenes a tiempo. |
| **Pedidos Pendientes al corte de 45s** | 4 pedidos pendientes | 0 pedidos pendientes | Con 2 motos hubo retraso; con 4 no quedó nada rezagado. |
| **Convocatorias sin Adjudicar (`REFUSE`)** | **14 rechazos por flota llena** | **1 solo rechazo transitorio** | **Se redujo el cuello de botella en un 93%.** |
| **Distancia Total Recorrida en la Ciudad** | 318 celdas | 584 celdas | Las 4 motos recorrieron mucho más terreno útil. |
| **Tiempo Promedio de Entrega por Cliente** | **36.8 segundos** | **21.4 segundos** | **Las pizzas llegaron 42% más rápido con 4 motos.** |
| **Tiempo Extra para Terminar lo Pendiente** | Se requirieron +38.5 segundos extra | 0 segundos extra (al día) | Las 2 motos tuvieron que trabajar casi 40s después de hora. |
| **Carga de Trabajo por Repartidor** | 5.0 pedidos por moto | 2.7 pedidos por moto | Con 2 motos la flota estuvo sobreexplotada. |

---

### Capturas de Métricas de Validación

![Captura Métricas N=2](img/metricas_n2.png)
*Figura 8: Tarjetas de métricas y resumen final para la configuración con $N=2$ motociclistas, evidenciando saturación y 14 convocatorias sin adjudicar.*

![Captura Métricas N=4](img/metricas_n4.png)
*Figura 9: Tarjetas de métricas y resumen final para la configuración con $N=4$ motociclistas, evidenciando fluidez, 0 pendientes y entrega 42% más veloz.*

---

### Explicación Sencilla de los Resultados

1. **Con 2 Repartidores ($N=2$):** Cada entrega completa (ir por la pizza, llevarla al cliente y volver al kiosco) toma entre 30 y 45 segundos. Como los pedidos entran cada 3 a 6 segundos, los 2 repartidores no se dan abasto. Enseguida andan los dos en la calle y cuando sale una pizza caliente, nadie puede ir por ella. Esto provocó **14 subastas fallidas** donde la APP tuvo que esperar a que alguien regresara. Cuando se cumplieron los 45 segundos, todavía quedaban 4 pedidos rezagados y la simulación tuvo que seguir corriendo casi 40 segundos extra para terminar de entregar todo.
2. **Con 4 Repartidores ($N=4$):** Al tener 4 motos con velocidades variadas, casi siempre había al menos un repartidor descansando en el kiosco listo para salir en cuanto salía una pizza del horno. Las subastas fallidas prácticamente desaparecieron (solo ocurrió 1 vez durante un pico), el tiempo de entrega promedio bajó de 36.8 a solo 21.4 segundos por cliente y a los 45 segundos no había ni un solo pedido retrasado.

---

## 10. Conclusiones

- **El modelo de agentes es ideal para logística:** Cada repartidor sabe su velocidad y su estado sin necesidad de que una base de datos central lo controle a la fuerza. Al usar subastas (**Contract Net**), el trabajo se asigna de manera natural al que está mejor capacitado y libre en ese momento.
- **Prolog y A\* garantizan viajes perfectos:** Integrar Prolog para el mapa permitió que los repartidores nunca se estrellen con edificios ni parques. Siempre toman el asfalto y siempre escogen la ruta más corta posible.
- **La arquitectura no se bloquea:** Gracias a las colas FIFO, las reservas temporales y los temporizadores de seguridad, el sistema demostró ser sumamente estable: no se traba cuando se satura la flota, no pierde pedidos y concluye ordenadamente cuando finaliza el tiempo de simulación.
