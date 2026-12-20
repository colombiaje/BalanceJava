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

- **Último build:** 199 (commit 6d7af20), **probado OK** (8-dic). Pendiente de probar: build 196 (renta y Fecha inicial 0).
- **Versión de BD:** **v46** (v46 vencimientos: `vencimientos.valor_estimado` y `vencimientos_facturas.valor` — valor a pagar opcional, 20-dic. 🛒 metas de compras al mes en SharedPreferences "meta_compras", sin BD (A50_MetaCompras). v45 artículos normalizados: `articulos` es el único dueño de nombre/unidad/decimales; `items_inventario` = relación cuenta+artículo (item_id, cuenta_id, articulo_id, activo); lecturas por la vista `v_items_inventario`; 📚 en Cuentas; 11-dic, build 218. v44 catálogo general, 10-dic; v41 vencimientos: cuenta de pago, bolsillo, segunda cuenta; v42 `vencimientos_pasos`; v43 `vencimientos_pasos.documento`).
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
