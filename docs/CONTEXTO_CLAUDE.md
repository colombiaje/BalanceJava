# Informe de contexto para Claude: BalanceJava (29-nov-2026)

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
   4. `gh workflow run build-apk.yml -R colombiaje/BalanceJava --ref pruebas`, y luego `gh run watch <id> --exit-status` hasta que termine.
   5. Dar el enlace `https://github.com/colombiaje/BalanceJava/releases/download/build-N/app-release.apk`.
   6. Actualizar el checklist (sección 4).
7. **Cambios de BD:** avisar siempre que el build cambia la base, para que Jorge haga el respaldo antes. Las migraciones son idempotentes y se llaman desde onCreate y onUpgrade.
8. **Cómo prueba Jorge:**
   - **13T (producción, datos reales en caliente):** instala el APK del enlace de GitHub encima de la app, sin desinstalar.
   - **Pad5 (pruebas críticas):** `git pull` en el PC y compila desde Android Studio, con los mismos datos del respaldo en Drive y sin exponer el 13T. Cuando conviene, también instala el APK de GitHub en la Pad5 (desinstalando antes si la última versión vino del PC).
9. **Imágenes:** Jorge señala con un círculo y una frase: "al tocar X pasa Y, quiero Z".
10. **Chats largos:** avisar cuando el rendimiento decaiga y preparar un informe como este.

## 3. Estado actual

- **Último build:** 146 (commit 4cf1a41), **probado OK**.
- **Versión de BD:** **v34**.
  - v33: `items_inventario.decimales`.
  - v34: tabla `inventario_omitidas`.

### Modelos y diseños ya desarrollados (referencia)

- **Fusión de cuentas** (`A39_FusionCuentas`): revisar y luego ejecutar en una transacción con cotejo. Mueve las líneas, el historial y las plantillas; suma el doc 0; borra el origen; bloquea la fusión si el origen tiene inventario. En F2 es el botón ⇄.
- **Inventario por artículo:**
  - Unidades como enteros escalados por 10^decimales (0 a 3 decimales; monedas con 3).
  - Costo promedio ponderado.
  - Pendientes 📦, omitir lo ya compensado, ⚖ ajuste de diferencia contra "Pat rentabilidad sana", historial (A13) y lista de artículos (A14).
  - **Informe 📊** (`A40`): por cuenta o por artículo, con fecha de corte, PDF y Excel ("igual a la vista" o "base de datos").
  - Se propone el último artículo usado en cada cuenta, guardado en preferencias.
- **Consulta auxiliar dentro de F2:** fragmento hijo (`consultaAuxiliarF2_XFl`) independiente de F1.
  - Se cierra con el título "Modificar cuenta", su línea de datos, ✎, ◀ ▶ o su propio ✕.
  - 🔍 consulta la cuenta cargada; si la consulta ya está abierta, pide "Escribir cuenta ▾".
- **Borrado de cuentas:** se permite si la cuenta solo tiene el saldo inicial en 0.
- **Otros ya hechos:** Sheets (columna "Se puede borrar"), informes F3_1 rediseñados, respaldos y puntos de restauración (`A32_Respaldos`), cierre por años y renta.

### Pendientes aplazados (anotados en el checklist)

- **Catálogo GENERAL de artículos:**
  - Nombre, unidad y decimales se definen una vez.
  - Cada cuenta funciona como bodega con su propio costo promedio.
  - Va junto con el **cierre con inventario** (BD v35): el historial guarda item, unidades y costo, y el cierre escribe el inventario inicial.
  - Mientras tanto, **no cerrar periodos que incluyan cuentas con inventario**.
- **Opcionales:**
  - P4: retirar "cierre de algunas cuentas" y "Cerrable".
  - P5: recuperar el historial desde un respaldo previo a un cierre.

## 4. Checklist (documento de Claude)

- Proyecto `PDWmDa57vYRAUZj1Re9fTe`, nodo `30e3985f-a62a`.
- Se actualiza con la herramienta de documentos (`update`):
  - `payload = {engine:"prose", ops:[{op:"replace", target:{kind:"find", find:{kind:"text", text:"<inicio de la entrada más reciente>"}}, with:{from:{kind:"inline", content:"<entrada nueva> · <inicio anterior>"}, as:"text"}}]}`
  - La entrada nueva va **antes** de la más reciente: "commit, build N, por probar (fecha): …".
  - Cuando Jorge confirma, se cambia "por probar" por "probado OK".
- Entrada más reciente hoy: "4cf1a41, build 146, probado OK (28-nov):".

## 5. Temas nuevos a desarrollar (decisiones de Jorge, 29-nov)

### A. Conciliación de cuentas (empezar por aquí)

**Uso:** uno o dos días antes del cierre de mes, o en cualquier momento, comparar el saldo de tarjetas de crédito y bancos contra la plataforma bancaria.

**Ya existe:**
- En la consulta de cuenta (F3_2): ✓ por línea, "Verificadas N/M", suma verificada y filtros. Pero **los ✓ no se guardan**.
- La marca "conciliable" de la cuenta. Es **otro caso**: sirve para que el documento muestre el saldo y se compare con un valor físico del momento. Puede relacionarse, pero no es lo mismo.

**Propuesta:** modo "⚖ Conciliar" en la consulta.
- Saldo del banco en **pesos corrientes** con su fecha; la app lo lleva a miles redondeando al mil más cercano.
- Muestra libros vs banco y la diferencia, con tolerancia de redondeo.
- Los ✓ quedan guardados.
- Historial de conciliaciones.

**Ayuda para hallar el error** (valor igual a la diferencia, o a la mitad si el signo está invertido):
- c1: registrado en el banco equivocado.
- c2: pago de tarjeta omitido.
- c3: traslado olvidado.

**Al conciliar puede tocar:** modificar un documento, registrar un faltante o eliminar un sobrante. Conviene ofrecer accesos directos a esas acciones.

**Requiere cambio de BD:** avisar para el respaldo.

### B. Vencimientos (unos 15: tarjetas, servicios públicos, inversiones)

- **Relación con las cuentas:** puede haber uno por cuenta (servicios, tarjetas) o **varios en una misma cuenta** (un banco con varios CDT).
- **Día variable:** cada mes se corrige la fecha real sobre el día habitual. Hay días en que coinciden varios.
- **Pasos previos:**
  - Servicios con débito automático: trasladar del bolsillo un día antes.
  - Inversiones (CDT, ahorro fijo): analizar la renovación unos dos días antes y luego controlar el vencimiento final.
- **Sin notificaciones del teléfono.** Como Jorge registra algo casi todos los días:
  - **alerta dentro de la app** cuando hay vencimientos próximos;
  - **lista de vencimientos** para revisar periódicamente.
  - Aplicar la mejor práctica.
- **Requiere cambio de BD.**

**Orden decidido:** Claude elige; se recomendó empezar por la conciliación, que se apoya en lo existente.
