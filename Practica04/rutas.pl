% ==============================================================================
% PRÁCTICA 04: MODELADO DE SISTEMAS MULTIAGENTES
% ARCHIVO: rutas.pl - BASE DE CONOCIMIENTO Y ALGORITMO A* EN PROLOG
% ==============================================================================
% Este archivo define:
% 1. La representación del tablero de 30x30 celdas de la ciudad.
% 2. La definición de calles transitables y obstáculos dinámicos.
% 3. El algoritmo de búsqueda informada A* con heurística Manhattan y costo unitario.
% 4. El formateo de la ruta en una cadena para su comunicación con JADE/JPL.
% ==============================================================================

% Importar la librería de listas asociativas (árboles AVL) para el conjunto cerrado de A*
:- use_module(library(assoc)).

% Declaración de predicados dinámicos que pueden agregarse o removerse en tiempo de ejecución
:- dynamic obstaculo/2.
:- dynamic dimension/2.

% Dimensión fija del tablero: 30 columnas (X) por 30 filas (Y)
dimension(30, 30).

% ------------------------------------------------------------------------------
% MATRIZ URBANA 30x30 OFICIAL CALIBRADA DE mapa.png (RF-01, RF-04)
% ------------------------------------------------------------------------------
% '1' = Asfalto de calle (transitable).
% '0' = Edificios negros/grises y parques con árboles verdes (INACCESIBLE).
fila_mapa(1,  "000001000100010000010000010001").
fila_mapa(2,  "000001000100010000010000010001").
fila_mapa(3,  "000001000100011111111111111111").
fila_mapa(4,  "000001000100010000010000010000").
fila_mapa(5,  "111111000111110000010000010000").
fila_mapa(6,  "011111111100010000010000010000").
fila_mapa(7,  "010001000100010000010000011111").
fila_mapa(8,  "010001000100010000010001110000").
fila_mapa(9,  "010001000100010001111110010000").
fila_mapa(10, "111111111100010000010010010000").
fila_mapa(11, "000001000111110000010010011111").
fila_mapa(12, "000001000100010000011111110000").
fila_mapa(13, "000001000100011111010000010000").
fila_mapa(14, "000001000100010001010000010000").
fila_mapa(15, "011111111111111111111111110000").
fila_mapa(16, "000001000010111111010000011111").
fila_mapa(17, "111001000010010011010000010000").
fila_mapa(18, "001111000010010001010000011110").
fila_mapa(19, "000001111110010001010000011110").
fila_mapa(20, "000111000010011111010000010000").
fila_mapa(21, "000101000011110001111111111000").
fila_mapa(22, "000101111110010001010000010000").
fila_mapa(23, "001111000010011111010000010000").
fila_mapa(24, "000001000010010001010000010000").
fila_mapa(25, "001001000111110001110000011111").
fila_mapa(26, "001001000100010000010000010000").
fila_mapa(27, "111111111100010000011111110000").
fila_mapa(28, "000001000100010000010000010000").
fila_mapa(29, "000001000100010000010000010000").
fila_mapa(30, "000001000100011111110000010000").

% ------------------------------------------------------------------------------
% INICIALIZACIÓN DEL MAPA DE LA MAQUETA
% ------------------------------------------------------------------------------
% Limpia los obstáculos previos y declara como obstáculo toda celda que
% contenga '0' en la matriz urbana (edificios negros y árboles verdes).
inicializar_mapa_maqueta :-
    retractall(obstaculo(_, _)),
    forall(
        (between(1, 30, Y), fila_mapa(Y, RowStr),
         between(1, 30, X), Idx is X - 1,
         sub_string(RowStr, Idx, 1, _, "0")),
        assertz(obstaculo(X, Y))
    ).

% ------------------------------------------------------------------------------
% CRITERIO DE TRANSITABILIDAD: celda_valida(X, Y)
% ------------------------------------------------------------------------------
% Una celda (X, Y) es transitable si y sólo si:
% 1. Su coordenada X se encuentra dentro de los límites del tablero [1, MaxX].
% 2. Su coordenada Y se encuentra dentro de los límites del tablero [1, MaxY].
% 3. NO está registrada como obstáculo (\+ obstaculo(X, Y)).
celda_valida(X, Y) :-
    dimension(MaxX, MaxY),
    X >= 1, X =< MaxX,
    Y >= 1, Y =< MaxY,
    \+ obstaculo(X, Y).

% ------------------------------------------------------------------------------
% GENERACIÓN DE VECINOS (4-CONECTIVIDAD)
% ------------------------------------------------------------------------------
% Los movimientos válidos permitidos son arriba, abajo, izquierda y derecha.
% No se permite el movimiento diagonal ni atravesar obstáculos (RF-01).
vecino(X, Y, NX, Y) :- NX is X + 1, celda_valida(NX, Y). % Mover a la derecha
vecino(X, Y, NX, Y) :- NX is X - 1, celda_valida(NX, Y). % Mover a la izquierda
vecino(X, Y, X, NY) :- NY is Y + 1, celda_valida(X, NY). % Mover hacia abajo
vecino(X, Y, X, NY) :- NY is Y - 1, celda_valida(X, NY). % Mover hacia arriba

% ------------------------------------------------------------------------------
% HEURÍSTICA MANHATTAN (RF-15)
% ------------------------------------------------------------------------------
% Distancia Manhattan: H = |X1 - X2| + |Y1 - Y2|
% Dado que el movimiento es en 4 direcciones con costo unitario, la heurística
% Manhattan es admisible (nunca sobrestima el costo real) y consistente.
manhattan(X1, Y1, X2, Y2, H) :-
    H is abs(X1 - X2) + abs(Y1 - Y2).

% ------------------------------------------------------------------------------
% ALGORITMO A* (RF-15, RF-16)
% ------------------------------------------------------------------------------
% Punto de entrada principal:
% a_estrella(+X1, +Y1, +X2, +Y2, -RutaTexto, -Costo)
% - X1, Y1: Coordenadas de inicio.
% - X2, Y2: Coordenadas meta (destino).
% - RutaTexto: Secuencia de celdas formateada como "X1,Y1;X2,Y2;...;Xn,Yn".
% - Costo: Número total de pasos / celdas recorridas (costo unitario = 1 por paso).
a_estrella(X1, Y1, X2, Y2, RutaTexto, Costo) :-
    celda_valida(X1, Y1),
    celda_valida(X2, Y2),
    manhattan(X1, Y1, X2, Y2, H0),
    empty_assoc(Visitados0),
    put_assoc(pos(X1, Y1), Visitados0, 0, Visitados1),
    % Estructura del nodo: nodo(F, G, X, Y, CaminoInvertido)
    astar_loop([nodo(H0, 0, X1, Y1, [pos(X1, Y1)])], Visitados1, X2, Y2, CaminoInv, Costo),
    reverse(CaminoInv, Camino),
    formatear_ruta(Camino, RutaTexto), !.

% Condición de término de A*: El primer nodo de la lista abierta es la meta (X, Y)
astar_loop([nodo(_, Costo, X, Y, CaminoInv) | _], _, X, Y, CaminoInv, Costo) :- !.

% Ciclo iterativo de expansión de A*:
astar_loop([nodo(_, G, X, Y, Camino) | RestoOpen], Visitados, MetaX, MetaY, SolCamino, SolCosto) :-
    findall(
        nodo(NF, NG, NX, NY, [pos(NX, NY) | Camino]),
        (
            vecino(X, Y, NX, NY),
            NG is G + 1, % Costo unitario de transición (RF-15)
            (   get_assoc(pos(NX, NY), Visitados, GPrevio)
            ->  NG < GPrevio % Podar si ya fue visitado con un costo menor o igual
            ;   true
            ),
            manhattan(NX, NY, MetaX, MetaY, NH),
            NF is NG + NH % Función de evaluación F = G + H
        ),
        Hijos
    ),
    actualizar_visitados(Hijos, Visitados, NuevosVisitados),
    append(RestoOpen, Hijos, OpenTemp),
    sort(1, @=<, OpenTemp, NuevoOpen), % Ordenar la lista abierta por valor F ascendente
    astar_loop(NuevoOpen, NuevosVisitados, MetaX, MetaY, SolCamino, SolCosto).

% Actualiza el conjunto cerrado / tabla de costos mínimos acumulados
actualizar_visitados([], V, V).
actualizar_visitados([nodo(_, G, X, Y, _) | Resto], VActual, VFinal) :-
    put_assoc(pos(X, Y), VActual, G, VSig),
    actualizar_visitados(Resto, VSig, VFinal).

% ------------------------------------------------------------------------------
% FORMATEO DE LA RUTA EN CADENA DE TEXTO
% ------------------------------------------------------------------------------
% Convierte la lista de posiciones [pos(X, Y), ...] a "X1,Y1;X2,Y2;...;Xn,Yn"
formatear_ruta([pos(X, Y)], Str) :-
    atomic_list_concat([X, ',', Y], Str), !.
formatear_ruta([pos(X, Y) | Resto], Str) :-
    formatear_ruta(Resto, StrResto),
    atomic_list_concat([X, ',', Y, ';', StrResto], Str).
