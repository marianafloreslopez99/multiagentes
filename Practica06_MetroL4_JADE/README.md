# Práctica 06 / Actividad 3.2 — Simulación Multiagente de la Línea 4 del Metro CDMX (Java/JADE)

**Instituto Politécnico Nacional (IPN) — Escuela Superior de Cómputo (ESCOM)**  
**Unidad de Aprendizaje:** Sistemas Multiagentes  

---

## 1. Cómo abrir y ejecutar directamente en IntelliJ IDEA

1. Descomprime el archivo `Practica06_MetroL4_JADE.zip`.
2. Abre **IntelliJ IDEA** -> `File` -> `Open...` y selecciona la carpeta **`Practica06_MetroL4_JADE`**.
3. El proyecto ya incluye:
   - La librería **`lib/jade.jar`** (y su código fuente `lib/jade-sources.jar`) preconfigurada en `.idea/libraries/jade.xml` y en `pom.xml`, por lo que **no necesitas configurar rutas externas manualmente**.
   - Las clases ya precompiladas en `out/production/Practica06_MetroL4_JADE` y un ejecutable directo `MetroL4_Simulacion_Ejecutable.jar`.
   - La configuración de ejecución **`Ejecutar Simulación Metro L4 (GUI)`** lista en la barra superior de IntelliJ.
4. Para ejecutar desde IntelliJ IDEA:
   - Haz clic en el botón verde **Run (`▶`)** sobre la configuración **`Ejecutar Simulación Metro L4 (GUI)`**, o bien abre `src/main/java/mx/ipn/escom/sma/metro4/Main.java`, haz clic derecho y selecciona **`Run 'Main.main()'`**.
5. *(Opcional)* Si deseas usar el `jade.jar` que te proporcionaron en laboratorio, simplemente reemplaza el archivo `lib/jade.jar` por el tuyo; todas las clases utilizan los paquetes oficiales estándar (`jade.core.Agent`, `jade.core.behaviours.*`, `jade.lang.acl.*`, `jade.wrapper.*`, `jade.domain.*`).

---

## 2. Arquitectura del Proyecto y Cumplimiento de la Rúbrica

| Paquete / Clase | Función y Criterio de la Rúbrica que Satisface |
| :--- | :--- |
| `config/SimConfig.java` | **Justificación de parámetros y decisiones:** Distancias oficiales (9.3 km), velocidad normal (36 km/h = 0.01 km/s), marcha lenta por lluvia (18 km/h = 0.005 km/s), umbrales de separación (0.50 km mínimo, 0.65 km preventivo, 0.58 km histéresis de reanudación), tiempos de parada (20 s), maniobra de inversión (25 s) y semilla estocástica reproducible. |
| `model/Linea4Mapa.java`, `EstacionInfo.java` | **Análisis y modelado del problema:** Define las 10 estaciones exactas de Martín Carrera (0.0 km) a Santa Anita (9.3 km) con sus distancias inter-estación (1300m, 1100m, 800m, 1000m, 1100m, 1100m, 900m, 1100m, 900m) y dos sentidos (`SUR` y `NORTE`). |
| `agents/TrenAgent.java` (10 instancias) | **Arquitectura de agentes (`Tren-01`..`Tren-10`):** Conserva identidad, posición puntual, sentido y estado operativo; ejecuta paradas por iniciativa propia, reporta periódicamente al PC y solicita inversión de vía/sentido en terminales. |
| `agents/EstacionAgent.java` (10 instancias) | **Arquitectura de agentes (`Estacion-01`..`Estacion-10`):** Gestiona condiciones locales por sentido (`SUR`/`NORTE`), atiende múltiples incidentes concurrentes y notifica su resolución al PC esperando confirmación `CONFIRM`. |
| `agents/PuestoControlAgent.java` (1 instancia) | **Reglas operativas y seguridad (`PuestoControl`):** Administra la cola de despacho en Martín Carrera (habilitando el siguiente tren cuando el precedente alcanza Talismán a 1.3 km), supervisa la separación de 0.50 km, activa marcha lenta por lluvia y gestiona eventos simultáneos mediante conjuntos de IDs (`Set<String>`) para que el cierre de un evento jamás elimine restricciones de otro activo. |
| `agents/GhostAgent.java` (1 instancia) | **Perturbaciones estocásticas (`Ghost`):** Genera probabilísticamente inicio/fin de lluvia, caída de persona a vías y caída de objeto (localizados por estación y sentido) sin controlar directamente a los trenes. |
| `protocol/ProtocoloFIPA.java` | **Protocolos e interacciones FIPA-ACL:** Mensajes `INFORM`, `REQUEST`, `AGREE`, `REFUSE` y `CONFIRM` bajo la ontología `ONTOLOGIA_METRO_L4_CDMX`, con número de secuencia (`seq`) para descartar mensajes tardíos y retransmisión automática por timeout ante pérdida de mensajes. |
| `gui/MetroSimulationGUI.java`, `PanelTrazadoLinea4.java`, `PanelDecisionesRubrica.java` | **Simulación, observación y pruebas:** Visualización en tiempo real del trazado de doble vía, trenes como puntos con su radio de seguridad de 0.50 km, monitor Sniffer FIPA-ACL, bitácora operativa, inyección de incidentes simultáneos y exportación de métricas. |
