# Informe de contexto para Claude: BalanceJava (4-dic-2026)

Pégalo, o adjúntalo, al inicio del chat nuevo. El código vive en GitHub: **colombiaje/BalanceJava**, rama **`pruebas`**. Al empezar, Claude clona el repositorio y lee este archivo (`docs/CONTEXTO_CLAUDE.md`).

## 1. Quién y qué

- **Jorge** es economista y asesor económico independiente en Colombia. "Enrique" también es él; por ejemplo, la cuenta CxC Enrique es suya.
- **App:** contabilidad personal en Android.
  - Java, SQLite (`balance.db`).
  - Paquete `com.jj.appbalancev31`.
  - Registros contables en **miles de pesos**, redondeados **siempre al mil más cercano**.

## 2. Metodología de trabajo (excelente según Jorge; mantenerla)

1. **Idioma:** todo en español, incluidos el chat, los comentarios del código y los commits.
2. **Respuestas:** breves y directas, en puntos numerados, explicando la **causa raíz** y no solo lo que cambió.
3. **Antes de programar:**
   - Diagnosticar y presentar opciones.
   - Preguntar cuando hay más de un camino razonable.
   - Antes de proponer alternativas prácticas, preguntar si son viables en su situación.
4. **Cambios conservadores:** no romper lo que funciona.
   - Los problemas ajenos que aparezcan se reportan, no se arreglan por defecto.
   - Primero los pendientes pequeños; lo complejo al final.
5. **Alarma de ~1/3 de círculo:** si una solución da vueltas sin avanzar (como el salto F2 → F1 en los builds 140-141), cambiar de estrategia a tiempo.
6. **Ciclo de entrega** (lo hace Claude):
   1. Verificar las llaves de los .java tocados con `python3 herramientas/llaves.py <archivo>` y los XML con `xml.dom.minidom`.
   2. `git commit` con el mensaje en español y este trailer:
      ```
      Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
      Claude-Session: <url de la sesión>
      ```
   3. `git -c push.negotiate=true push -q origin HEAD:pruebas`
   4. `gh workflow run build-apk.yml -R colombiaje/BalanceJava --ref pruebas`, y luego consultar `gh run view <id> --json status,conclusion` cada 10 s hasta que termine (`gh run watch` a veces falla con HTTP 502). El número de build sale de `gh api repos/colombiaje/BalanceJava/releases?per_page=1 -q '.[0].tag_name'`.
   5. Dar el enlace `https://github.com/colombiaje/BalanceJava/releases/download/build-N/app-release.apk`.
   6. Actualizar el checklist (sección 4).
7. **Cambios de BD:** avisar siempre que el build cambia la base, para que Jorge haga el respaldo antes. Las migraciones son idempotentes y se llaman desde onCreate y onUpgrade.
8. **Cómo prueba Jorge:**
   - **13T (producción, datos reales en caliente):** instala el APK del enlace de GitHub encima de la app, sin desinstalar.
   - **Pad5 (pruebas críticas):** `git pull` en el PC y compila desde Android Studio, con los mismos datos del respaldo en Drive y sin exponer el 13T. Cuando conviene, también instala el APK de GitHub en la Pad5 (desinstalando antes si la última versión vino del PC).
9. **Imágenes:** Jorge señala con un círculo y una frase: "al tocar X pasa Y, quiero Z".
10. **Chats largos:** avisar cuando el rendimiento decaiga y preparar un informe como este.
11. **Agrupa en un solo chat por tema** y no mezcla temas; lo de otro tema va en un informe aparte.
12. **Trato:** Jorge es cordial y suele despedirse con "Dios te bendiga"; hace pausas frecuentes ("vamos a una pausa") y vuelve con imágenes anotadas.

## 3. Estado actual

- **Último build:** 250 (1-ene-2027), **probado OK**; rama de respaldo `respaldo-build-250` (commit 3664091). Builds 249–250: retirada la opción de cierre 'Interno de algunas cuentas' (la renta pasa a ser la 2); listas plegables en ⏰ y ⚖ (A43_FiltroLista.Plegables); volver a Informes tras editar un documento (A52_VolverInformes). Antes, 248: Builds 241–248: vencimientos con período desde/hasta (BD v47) y orden de la lista (📋 Todo / 📂 Por categoría × 📅 Por vencimiento / 🔤 A-Z; el botón muestra la opción a la que se pasa); conciliación con 📒 Auxiliar = consulta de F1 tal cual + "⚖ Volver a conciliar" (también sobre F3_2). Ver bitácora del checklist.
- **Versión de BD:** **v47** (v47 `vencimientos_facturas.periodo_desde/periodo_hasta`, 24-dic; v46 vencimientos: `vencimientos.valor_estimado` y `vencimientos_facturas.valor` — valor a pagar opcional, 20-dic. 🛒 metas de compras al mes en SharedPreferences "meta_compras", sin BD (A50_MetaCompras). v45 artículos normalizados: `articulos` es el único dueño de nombre/unidad/decimales; `items_inventario` = relación cuenta+artículo (item_id, cuenta_id, articulo_id, activo); lecturas por la vista `v_items_inventario`; 📚 en Cuentas; 11-dic, build 218. v44 catálogo general, 10-dic; v41 vencimientos: cuenta de pago, bolsillo, segunda cuenta; v42 `vencimientos_pasos`; v43 `vencimientos_pasos.documento`).
- Hechos 8-dic: indicadores ⏰ y ⚖ (A46) a los lados de la fila de sumas de F1; A conciliar = una sola línea automática (B12.recalcularLineaConciliacion); renta con fecha efectiva (c8 o c7); F2 lista A-Z completa (alto medido con el recorte real de la lista).
  - v35: `conciliacion` y `conciliacion_marcas`.
  - v36–v37: `vencimientos` (+ `periodo_meses`, `holgura`).
  - v38–v39: `vencimientos.fecha_confirmada`; tabla `vencimientos_facturas` (fecha = pago oportuno; `suspension`, `ref_actual`, `ref_proxima` opcionales).
  - v40: tabla `registro_cambios` (contador) con triggers AFTER INSERT/UPDATE/DELETE en todas las tablas de datos (no en `cache_*`); `asegurarRegistroCambios(db)` se llama en onCreate y SIEMPRE al final de onUpgrade.
- **Cierre con inventario** queda para una BD futura (v41+).

### Modelos ya desarrollados (referencia)

- **Conciliación** (`A1BASES/A41_Conciliacion.java`, botón ⚖ en F2):
  - Lista de cuentas en conciliación con estado (sin conciliar / ✓ conciliada al … con Libros, Banco, Dif. y "hecha el …" / ⚠ modificada después / en curso), ＋ arriba, filtro arriba, resaltado de la última cuenta.
  - Pantalla de conciliar: saldo del banco en pesos (a miles, redondeo medio arriba), corte, cierre automático cuando cuadra (±1; al abrir, tras 2 s sin escribir o con ✓ del teclado), único botón "¿Queda descuadrada por causas externas?".
  - Líneas en tabla tipo F3 (Fecha · Doc · Valor rojo/verde · ✓ · Descripción), anchos medidos con la letra real, alto según filas con tope (26 % celular / 40 % tableta), diálogo al 96 % del ancho.
  - Ventana de líneas: "Desde último cuadre" (incluye ese día) o "Último mes"; las pistas solo en la ventana.
  - Pistas fase 3: c1 valor = diferencia; c2 = mitad; c3 transposición de dígitos (fila amarilla).
  - Ida y vuelta con F1: botón flotante "⚖ Volver a conciliar", alarma "⚠ Cambió un saldo ya conciliado" al guardar/borrar en F1.
- **Vencimientos** (`A1BASES/A42_Vencimientos.java`, botón ⏰ en F2; indicador arriba a la izquierda en F1):
  - Lista por categoría (PASIVO, ACTIVO, …) y fecha; colores rojo vencido / naranja HOY-MAÑANA / amarillo en aviso / verde lejos; resumen "🔴 N vencido(s) · M pendiente(s)"; ＋ y filtro arriba.
  - Formulario: categoría arriba, nombre, botón de estado (✔ Fecha vencida rojo / 🟠 Hoy se vence / Aún no se vence verde), 🧾 Pago oportuno, 💳 Historial de pagos, 📆 Historial de facturas, periodicidad (1, 2, 3, 6, 12 meses), cuenta filtrada por categoría, días de aviso, paso previo (sugerencias por categoría), 🗑 Eliminar.
  - Inversiones (ACTIVO, vencimiento único): renovada 90/180/360 días / otra fecha / cambió de destino / se cerró.
  - **Estimación del próximo pago oportuno por capas:** (1) fecha de la próxima factura + distancia típica factura→pago (validada contra la periodicidad 0,5–1,6); (2) intervalo típico entre pagos (mediana de 6, saltos fuera de rango descartados); (3) mismo día del período siguiente. La estimada se ve con ≈ y dice de dónde salió. Energía usa la lectura (fin del período facturado y próxima lectura); agua es bimestral (factura y próxima factura).
- **Respaldos** (`A32_Respaldos`, pantalla F7):
  - Automático al guardar/borrar documento, al crear/modificar/borrar cuenta, y **al pasar la app a segundo plano si `registro_cambios` cambió** desde el último respaldo (C2_ActivityMenu.onStop).
  - La verificación de filas excluye `cache_encabezado`/`cache_registros` (carrera con F1) y reintenta una vez.
  - F7 muestra "Último automático": hora, origen, Local ✓/✗ y Drive ✓/✗ con motivo.
- **Filtro de listas** reutilizable: `A1BASES/A43_FiltroLista.java` (sin mayúsculas ni tildes, por palabras).
- Anteriores: fusión de cuentas (A39), inventario por artículo (A12–A14, A40), consulta auxiliar en F2, Sheets, informes F3_1, cierres por años y renta.

### ⭐ Lista vigente de pendientes (limpieza del 8-dic, aprobada por Jorge; ver checklist "LIMPIEZA DE PENDIENTES")

- Sencillos: (8) renta y Fecha inicial 0 → hecho en build 196, por probar; (9) cerrado 8-dic: lista de cuentas de F2 en A-Z y completa (builds 197-199).
- Complejos: (10) cobros periódicos ACTIVO por cobrar (faltan respuestas a, b, c); (11) agregar líneas al documento del día existente; (12) programador de inversiones; (13) catálogo general de artículos + cierre con inventario; (14) repaso de inventario hacia atrás en F1; (15) informe a fecha de corte.
- De Jorge, sin código: (16) configurar cuentas completas en F2; (17) cerrado 8-dic (ya corregido en el 13T); (18) prueba v2 → v29 en otro equipo; (19) transaccion_id en CSV y visualización del informe.
- Hechos el 8-dic: indicadores ⏰ y ⚖ (A46) a los lados de la fila de sumas de F1; A conciliar con una sola línea automática (B12.recalcularLineaConciliacion, builds 194-195).

### Pendientes aplazados (histórico, ver la lista vigente arriba)

- **Cobros periódicos (ACTIVO por cobrar)** en vencimientos: Jorge dijo que sí tiene; faltan respuestas: (a) cuáles cobros, (b) si tienen cuenta propia por cobrar, (c) vigilar solo la fecha o también el valor.
- **Programador de inversiones** (tasas, periodicidad de intereses).
- Catálogo GENERAL de artículos + cierre con inventario (no cerrar periodos con cuentas de inventario mientras tanto).
- Opcionales P4 y P5 (ver checklist).

## 4. Checklist (documento de Claude)

- Proyecto `PDWmDa57vYRAUZj1Re9fTe`, nodo `30e3985f-a62a`.
- Se actualiza con la herramienta de documentos (`update`):
  - `payload = {engine:"prose", ops:[{op:"replace", target:{kind:"find", find:{kind:"text", text:"<inicio de la entrada más reciente>"}}, with:{from:{kind:"inline", content:"<entrada nueva> · <inicio anterior>"}, as:"text"}}]}`
  - La entrada nueva va **antes** de la más reciente: "commit, build N, por probar (fecha): …".
  - Cuando Jorge confirma, se cambia "por probar" por "probado OK".
- ⚠ Desde el 10-dic el párrafo viejo llegó al límite de tamaño: las entradas nuevas van en el párrafo "BITÁCORA DESDE EL 10-DIC" (arriba del viejo), la más reciente primero, usando `find` sobre el texto tras "la más reciente primero): ".
- Entrada más reciente antes del 10-dic (8-dic): "6d7af20, build 199, probado OK (8-dic, …". Debajo está la entrada "LIMPIEZA DE PENDIENTES (8-dic)" con la única lista vigente.

## 5. Proyecto vencimientos → registro contable en tiempo real (aprobado 3-dic) — ✅ TERMINADO (6-dic, builds 180-188, BD v43)

**Estado final (probado por Jorge en Pad5):**
- Cada vencimiento: 🏦 cuenta de pago (pasivos arrancan con Banco Popular), 👛 bolsillo (vacío = interno del banco: el traslado es solo recordatorio; con cuenta = el traslado lleva registro) y ➕ segunda cuenta (energía + aseo).
- Aviso del teléfono a la hora que elija el usuario (7:00 a.m. por defecto), alarma exacta (A44_AvisosVencimientos), diagnóstico en ⏰ › 🔔. En Xiaomi: Inicio automático, batería sin restricciones.
- "✔ Ya trasladé" / "✔ Ya pagué" (tabla vencimientos_pasos: HECHO / PENDIENTE / REGISTRADO + documento).
- 📝 una fila por vencimiento y período, aparece tras "Ya pagué"; traslado y pago van en UN documento (el traslado espera al pago). Tocarla pide valores y arma el borrador en F1 › Nuevo (A45_RegistroVencimientos, camino de A17; con F1 a la vista usa irAAreaYRestaurarDesdeVisor). Signos: + débito, − crédito. Descripción "(venció d/m/aaaa)": identifica el borrador, no cambiarla en F1.
- Al guardar en F1 (se detecta en forma perezosa: lista, vencimiento, indicador) el 📝 queda ✅ con su documento y el vencimiento pasa solo al siguiente período (≈). Botón "✅ Registros por período".
- Ideas no hechas: agregar al documento del día ya existente (opción b, área Edición).

### Diseño original (histórico)

**Problema (Jorge):** al vencer algo, el usuario hace fuera de la app lo que debe (trasladar del bolsillo, pagar por PSE…), pero olvida hacer los registros contables y solo lo nota al conciliar. Lo extemporáneo no conviene: la contabilidad debe reflejar en tiempo real la trazabilidad de lo que ocurre.

**Decisiones de Jorge (4-dic):**
- a. **Sí** notificaciones del teléfono (fuera de la app). Hora: **por confirmar** (se propuso 7:00 a.m.).
- b. **Sin plantillas.** Se registra en el **documento del día**: si no existe se crea; si existe se edita. Se **abre F1** con las líneas agregadas y Jorge **confirma con Guardar** (así pasa por validaciones, respaldo y avisos de conciliación).
  - En pasivos: se **debita la cuenta configurada** del vencimiento y se **acredita la cuenta de pago** (hoy **Banco Popular**; dejarla configurable porque puede cambiar).
  - Excepción: **energía** cobra dos pasivos juntos (**energía y aseo**): segunda cuenta opcional en el vencimiento y un valor por cada una al registrar.
- c. El **valor siempre es variable**: se escribe al registrar.
- d. Los **pasos de pasivos son iguales para todos**: trasladar del bolsillo (el día anterior) → pagar. Objetivo: que el dinero gane rentabilidad en el bolsillo hasta el día del traslado.
- **Bolsillo:** es una separación interna del banco dentro de la cuenta principal del titular; si no se traslada antes del pago, el pago se rechaza. **Por aclarar en el chat nuevo:** si el bolsillo está modelado como cuenta aparte en la app (entonces el traslado necesita su propio registro) o no (entonces solo es un paso de recordatorio sin registro).
- Jorge: "como son procesos un poco fuera de lo común… no te preocupes por ahora; en vivo vamos afinando".

**Fases propuestas (de lo sencillo a lo complejo):**
1. Pasos, pendientes y avisos: en cada vencimiento de pasivo "✔ Ya trasladé" y "✔ Ya pagué"; cada uno deja un 📝 registro pendiente visible en F1 junto al ⏰; notificaciones el día del aviso previo y el día del vencimiento.
2. Registrar: al tocar un pendiente se piden los valores y se abre F1 con el documento del día (nuevo o existente) con las líneas agregadas; Jorge revisa y Guardar. Antes de programar, estudiar cómo F1 abre un documento para editar (Canal D, `acciones.abrirDocumento`) y cómo inyectar líneas en `listaDocumento_ArrayLTT`.
3. Cierre: al guardar se cierra el pendiente; avisar si se pasa al siguiente período con pendientes; la conciliación muestra "Falta registrar…" como primera pista.

**Al empezar el chat nuevo:** clonar, leer este archivo, revisar `A42_Vencimientos.java` y el flujo de guardado de F1 (`B1_F1Support/inflateunits/ExecuteButtonsUnit.java`, `B12_DocumentPersistence`), y preguntar a Jorge la hora de notificaciones y lo del bolsillo antes de programar.


## 6. Hechos 11–20 dic (builds 227–240, todos probados OK)

- F2 Cuentas: barra de íconos en dos líneas (＋ ✎ ☰ 🔍 ⚙ ⇄ / ⚖ ⏰ 📚 🔢 ⏻); se descartó la prueba de dos vistas.
- Conciliación (A41): botones "＋ Nuevo documento" y "📝 Editar documento según fecha" (fecha libre → documentos del día → Edición de F1 → vuelve a la conciliación; desde F2 vía `F1.pendienteAbrirEnEdicion`).
- 🛒 Metas de compras al mes (`A1BASES/A50_MetaCompras.java`, sin BD: SharedPreferences "meta_compras", clave = cuenta_id):
  - Meta en F2 › Modificar cuenta (botón carrito junto a ◀ ▶). CxP TC Davibank 9, Banco Davibank Flexicuenta 6.
  - Conteo calculado siempre: guardadas del mes calendario (sin el documento abierto) + líneas en pantalla.
  - Compra = negativo en la cuenta cuya descripción dice "compra" (Jorge la usará desde enero 2027), o: el documento tiene alguna positiva en cuenta no efectivo/bancos ni pasivo Y la línea no tiene pareja (mismo valor o misma descripción) positiva en efectivo/bancos o pasivo.
  - Nunca cuentan descripciones con: seguro, manejo, interés, 4x1000, 4 x 1000, por mil, GMF, giro, traslado.
  - Aviso A47 al agregar una línea que sube el conteo ("compra x de N", "meta cumplida"); botón carrito en F1 (fila de Cuentas, solo si hay metas) con el acumulado del mes.
- Vencimientos (BD v46): `vencimientos.valor_estimado` (formulario, "💲 Valor estimado") y `vencimientos_facturas.valor` ("💲 Valor a pagar" en la ventana 🧾 Pago oportuno). Lista: "💲 A pagar $ X" o "≈ $ X (estimado)". Al registrar (A45) el valor viene escrito con nota "puedes corregirlo" (total si hay segunda cuenta). Un solo valor.
- F1 Editar: la línea automática de "A conciliar" no se recalcula al modificar otras líneas; solo si el usuario escribe el Físico en esa edición (`F1.fisicoTocadoEnEdicion`, B12.recalcularLineaConciliacion). Causa raíz: recálculo con el Físico en pantalla y el saldo de hoy.

## 7. PRÓXIMO PROYECTO: pesos exactos (tamaño de las cifras) — EN DISEÑO, nada programado

### DECISIÓN FINAL (1-ene-2027, Jorge) — MILES CON UN DECIMAL ← empezar por aquí en el chat nuevo
- **Qué es:** Jorge sigue escribiendo en miles y agrega UN decimal: $350.400 se escribe **350,4** (antes 350). Precisión $100. Por dentro se guarda como entero en décimas de mil (350,4 → 3504), pero eso es invisible para él.
- **Migración (BD v48):** multiplicar ×10 TODAS las columnas de dinero (lista abajo). No cambia ningún valor: 2026 hacia atrás queda con el decimal en 0 (350 → 350,0). Cierres, historial, foto de renta, ajustes y soportes siguen cuadrando si NINGUNA columna queda sin migrar. Revisar todo cálculo que asume miles: conciliación (`aMiles` del saldo en pesos → a décimas), renta (formulario 210 en miles: ÷10 y redondear al reportar; topes UVT), Sheets/Excel/PDF, respaldos CSV (marcar unidad), inventario (precio_unitario REAL).
- **Pantallas:** mostrar 350,4 (coma decimal; miles con punto: 19.824,5). **Entrada:** aceptar coma o punto como decimal cuando hay un solo dígito después (Jorge escribió '350.4'); confirmar con él si un punto con 3 dígitos después ('19.824') es separador de miles.
- **Cómo probar (aprobado):** rama aparte `prueba-decimal` y APK con OTRO applicationId/nombre ('Balance prueba') que se instala AL LADO de la real en la Pad5, con su propia base (copia restaurada de un respaldo). La app real no se toca. Fase 1: F1 (escribir y ver), saldos de F2, Informes F3, conciliación; exportaciones después. En la prueba también se ensaya un cierre 2026 con la base migrada para compararlo con el cierre real.
- **Orden:** (1) cierre 2026 en la app REAL, en miles, como está; (2) prueba completa en 'Balance prueba'; (3) solo cuando todo coincida, se pasa la app real.
- **Saldos iniciales 2027 más reales:** tras el cierre y la migración, pantalla 'Ajustar saldos iniciales': Jorge escribe el saldo exacto al 31/12 (extracto/certificado) por cuenta; se corrige el doc 0 y la diferencia va a **'PAT Rentabilidad sana'** (cuenta de patrimonio de Jorge) para que la partida doble cuadre.

### Avance de la prueba (1-ene-2027)
- **Etapa 1 PROBADA OK** (saldos iguales; rama `prueba-decimal`, commit 5ed08ca, build 251): app "Balance prueba" aislada, todavía en miles y BD v47.
  - `gradle.properties › appPrueba=true` SOLO en `prueba-decimal` (en `pruebas`/`desarrollo` debe quedar false al fusionar). `A1BASES/A53_Entorno.java` centraliza carpeta, autoridad de archivos y ES_PRUEBA.
  - Causa del aislamiento: las dos apps compartirían la carpeta `Balance` y las carpetas de Drive, cuya rotación borra copias. La prueba usa `Balance prueba`, prefijo PRUEBA, sin Drive/Sheets ni avisos; Respaldos › Restaurar (este equipo) lista también los de la app real y los .db de Descargas.
  - Compilar: `gh workflow run build-apk.yml -R colombiaje/BalanceJava --ref prueba-decimal -f rama=prueba-decimal`. El APK también sale como build-N: decir siempre a Jorge cuál app es.
- **Etapa 2: F1, Informes, conciliación ($100) y renta por renglón PROBADOS OK por Jorge (1-ene); resto por probar** (rama `prueba-decimal`, commit 8e0b00e, build 253, BD v48):
  - `A1BASES/A54_Dinero.java` = única puerta entre la cifra guardada (décimas de mil) y el texto: `texto` (pantalla), `editable` (campos), `leer`/`entero`/`largo` (entrada), `csv`/`deCsv`, `campo` (teclado). Su mapa `COLUMNAS` lo usan la migración y las exportaciones. Regla: nada de dinero se convierte a texto ni se lee fuera de esa clase.
  - Decisiones de Jorge (1-ene): formato colombiano, coma decimal y punto de miles (19.824 = diecinueve mil… miles); conciliación cuadra con diferencia de hasta $100.
  - Criterios de Claude: el decimal va SOLO con coma ('350.4' y '100.6' se rechazan con aviso, desde build-255, commit 05d9c68, por probar); dos decimales se rechazan; el ',0' no se muestra.
  - ⚠ `foto_renta_anual.movimientos` es un CONTEO: no se multiplica (el inventario de abajo lo lista por error).
  - CSV en miles con punto decimal (350.4): los viejos se leen igual, sin marcar unidad.
- **Ajuste: renglones OK; unidades con coma corregidas después** (commit d04d7a6, build 254):
  - Unidades de inventario con coma decimal y punto de miles (`A54_Dinero.unidades` / `unidadesEscritas`); en artículos de 3 decimales '40.010' sin coma se rechaza por ambiguo.
  - Formulario 210: se redondea al mil el total de cada RENGLÓN, no cada cuenta (art. 577 E.T.; Concepto DIAN 23890 de 1988); los calculados salen de los renglones redondeados.
- **Falta antes de pasar a la app real (orden aprobado por Jorge):** Sheets YA PROGRAMADO (commit a599ee9, build 256) y SIN PROBAR en vivo: Jorge decidió (1-ene) probarlo al pasar a la app real, con respaldo antes (enviar transacciones y cuentas, corregir un valor con decimal, traer, revisar vista previa; y la plantilla de saldos). `A54_Dinero.deHoja` lee el Valor; dentro de A36 todo va en décimas. Siguiente: ensayo del cierre 2026; pantalla 'Ajustar saldos iniciales'.
- ⛔ **NO cerrar 2026 (ni en la app real ni en la prueba) hasta resolver el inventario** (hallado 1-ene al preparar el ensayo, leyendo el código; sin reproducir en equipo): `A37_CierrePeriodo.ejecutar` borra las líneas del período y `transacciones_inventario` cuelga de ellas con ON DELETE CASCADE (llaves foráneas activas). Se perderían unidades y costo de los artículos, el saldo contable quedaría bien y el cotejo del cierre no avisa. Propuesta a Jorge: saldo inicial por artículo (línea de doc 0 con unidades y costo) y copia de los movimientos del año; espera su decisión.
- **DECISIÓN (2-ene; Jorge delegó en Claude lo más conveniente):** orden = revisión final del año → foto de renta → cierre solo si se quiere (nunca la foto después: el cierre borra el año y deja el doc 0 con fecha 1-ene). 2026 NO se cierra por ahora; esto reemplaza el ensayo del cierre y el cierre con inventario. **Foto de renta LLEVADA A LA APP REAL (rama pruebas, commit 51b9788, build 260, sigue en BD v47 y en miles; POR PROBAR).** Build 259 (287f05d, prueba-decimal, POR PROBAR): vista previa antes de tomar la foto (contrarias de→a, y foto anterior frente a nueva), dentro de una transacción que se deshace. Build 258 (d177f19, PROBADO OK 2-ene): al tomar la foto, las contrarias sin decidir pasan solas al renglón sugerido (decision = "sugerida"). Build 257 (5c2b1ee, prueba-decimal, PROBADO OK por Jorge 2-ene): botón 'Tomar foto de renta' sin cerrar, fecha de la foto, aviso de desactualizada, pregunta por ajustes anteriores. App real build 260 PROBADA OK por Jorge (2-ene). **Decisión de Jorge (2-ene): los saldos contrarios se quedan en su renglón y se depuran A MANO**, con aviso; en prueba 8f8cfe8 (build 261) y en la app real b1cda6d (build 262), con fallo hallado por Jorge: la elección solo se guardaba al pasar a un comparativo. Corregido con 'Guardar depuración' y pregunta al salir: 45fec0e (build 263, prueba) y b7ab0aa (build 264, app real), POR PROBAR. **'Saldos reales al cierre'** (Cierres › 3; prueba-decimal b40ab97, build 261, BD v49 tabla `saldo_real`, POR PROBAR, solo en la prueba): borrador de saldos por cuenta y año (2025 y 2026); el documento de ajuste sale a F1 › Nuevo solo cuando Jorge lo pide, con fecha 31/12 del año (no 1-ene: así la foto ya lo incluye) contra PAT Rentabilidad sana. Primero el año más antiguo. **PROBADO OK por Jorge (2-ene, build 265): aviso en el renglón, documento guardado en F1, saldos corregidos y reporte fiscal.** 2025 completo PROBADO OK (2-ene). **DECIMAL FUSIONADO EN `pruebas` (app real, BD v49, appPrueba=false, build 266), PROBADO OK por Jorge en la Pad 5 (2-ene): saldos, foto, saldos reales, coma decimal y conciliación de $100. Siguiente: Sheets en vivo, luego el 13T:** al abrir por primera vez guarda sola una copia 'antes-del-decimal_v47' y solo entonces convierte. Versión anterior en miles: rama `respaldo-build-264` / build 264. El 13T sigue en v47: mientras tanto NO pasar datos de la Pad al 13T (ni .db, ni CSV, ni Sheets). Sheets en vivo PROBADO OK (2-ene, build 266). Paso al 13T: instalar 266 y restaurar allí el .db v49 de la Pad (comparados los respaldos de ambos el 2-ene: la Pad contiene todo lo del 13T más correcciones del 1-ene; sin documentos de prueba). Falta: hacer ese paso, actualizar el 13T y fusionar en `desarrollo`. Cuentas con inventario excluidas. Build 265 (74cba8a): la cifra mal escrita se marca en su renglón (saldos reales y soportes); pauta de Jorge: en tablas largas el error se avisa en la fila, no solo al guardar. La foto de un año cerrado se puede tomar mientras sus saldos sigan en el doc 0 del día siguiente (sirve para 2025, base del comparativo). Pendiente: llevarlo a la app real junto con el decimal; los datos definitivos se registran allí.
- **Reporte de renta 2026 distorsionado (1-ene, causa confirmada en el respaldo v47 de la Pad 5):** F4 › renta usa la foto guardada si existe, y la de 2026 es una foto de PRUEBA del 3-nov-2026, con 7 sesiones de ajuste de prueba (7–8 nov). No es cálculo ni decimal; los documentos de esos ajustes no están en transacciones. ⚠ `tomarFotoRentaAnual` reemplaza la foto pero NO borra `ajuste_renta`: se sumarían a la foto real. Propuesto a Jorge (espera su decisión): foto sin cierre, fecha de la foto y aviso de desactualizada, y quitar los ajustes de prueba. También se le propuso NO cerrar 2026 (solo foto): sin cierre, el inventario queda intacto y no hace falta el cambio de BD.
- En décimas de mil el int32 llega a ~$214.000 millones: no hace falta pasar a long para esta opción.

### Decisión (27-dic, Jorge)
- 2026 se cierra en miles, sin cambios (renta AG 2026 se declara ago–oct 2027). Los certificados prevalecen y se cotejan por total (pregunta 1 respondida; `soporte_renta.valor_certificado` ya existe).
- Efecto del redondeo en cifras sin certificado: ±$9.000 típico con 1.000 movimientos (máx. realista ~±$27.000); se ajusta a mano al declarar si hace falta.
- Opción B en 2027, después del cierre de 2026, por fases (primero int → long), probando en Pad5. Quedan por responder las preguntas 2 y 3.
- La migración de pesos exactos será BD v48 (v47 ya se usó en vencimientos).

### Problema (planteado por Jorge, 11-dic)
1. Hoy las cifras en pesos se escriben y guardan **en miles** (350 = $350.000); Jorge divide mentalmente entre 1000.
2. Para un usuario universal es una barrera.
3. Efecto fiscal: redondear cada movimiento al mil distorsiona en el año los totales frente a la exógena y a los certificados bancarios. (El formulario 210 sí va en múltiplos de mil: el problema es redondear cada movimiento, no el total.)
4. Por inflación/devaluación las cifras colombianas son grandes. Jorge pide una solución ingeniosa/disruptiva.

### Opciones presentadas (sin decidir)
- **A (conservadora):** seguir en miles + "ajuste por redondeo" al cuadrar con certificado/exógena (en ⚖ Conciliar). Sin cambio de BD.
- **B (de fondo):** guardar pesos exactos (enteros de 64 bits) + unidad de visualización por usuario (pesos / miles "k" / millones "M") + entrada inteligente (escribir en la unidad elegida con vista previa "350 → $350.000", sufijos `350k`, `1,2m`, tecla `000`; pesos exactos cuando se necesiten). Migración BD v47: ×1000 todos los valores en pesos; el pasado queda redondeado.
- **C (recomendada):** B + ajuste de A para el año en curso.

### Preguntas pendientes a Jorge (hacerlas antes de programar)
1. ¿Certificados/exógena se cotejan movimiento por movimiento o por saldo/total anual? (si es total, A ya resuelve lo fiscal)
2. ¿Escribir con sufijos (`350k`) o seguir en miles viendo debajo la cifra en pesos?
3. ¿Lo que se envía a terceros (app/Sheets) debe ir en pesos completos?

### Inventario técnico (para dimensionar; verificar en el código)
- **Modelo Java en int32:** `A3_2_TipoTransaccionesGetsYSets.tipoT_5Value_Integer` (Integer) y sumas/variables int en F1/B11/B12 ($netoT, $dAc, $sAc…). En pesos, int32 llega a 2.147.483.647 (≈ $2.147 millones): patrimonios grandes lo desbordan → pasar a long/Long es parte obligatoria de B. A45 ya valida "Valor demasiado grande" contra Integer.MAX_VALUE.
- **Columnas de dinero en BD (hoy en miles salvo indicación):** `transacciones.c5_Valor`; `cache_registros.c5_Valor`; `historial.c5_Valor`; `conciliacion_marcas.c5_Valor`; `conciliacion.banco_ultimo`, `libros_ultimo`, `diferencia_aceptada` (miles) y `en_curso_banco_pesos` (YA en pesos, se redondea a miles al cuadrar); `plantilla_item.valor` (y anterior); `foto_renta_anual.saldo/movimientos`; `ajuste_renta*.valor`, `valor_reporte`, `valor_correcto`; `soporte_renta.valor_certificado`; `transacciones_inventario.precio_unitario`, `costo_total` (INTEGER) y `cache_registros.precio_unitario_inventario` (REAL); `vencimientos.valor_estimado`, `vencimientos_facturas.valor`.
- **Monedas extranjeras:** cuentas "Efectivo y bancos en moneda extranjera" e inventario de divisas (Dólar/Euro digital/efectivo): confirmar que sus valores en pesos siguen la misma regla y que las unidades del inventario no se multiplican.
- **Salidas:** Excel/PDF (informes F3, A40 inventario), Enviar a Sheets (A33), renta (formulario 210 en múltiplos de mil: redondear al reportar), respaldos CSV/importación (A5_1_BackupManager: un respaldo viejo en miles debe convertirse al restaurar → marcar la unidad en el respaldo).
- **Entrada:** valor_XEt de F1 (DecimalFormat "#,##0"), calculadora F6, diálogos de inventario (B12), conciliación (ya pide pesos), vencimientos (A42/A45), metas 🛒 no usan valores.
- Plan sugerido por fases: (1) long en el modelo sin cambiar unidad; (2) capa de formato/entrada con unidad de visualización; (3) migración v47 ×1000 con respaldo y prueba en Pad5 con copia del 13T; (4) salidas y respaldos; (5) ajuste por redondeo del año en curso.
