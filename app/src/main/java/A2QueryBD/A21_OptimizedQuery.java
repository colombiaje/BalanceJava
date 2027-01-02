package A2QueryBD;

import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

import A1BASES.A1_1_AyudanteBD;
import A1BASES.A3_1_TipoCuentasGetsYSets;
import A1BASES.A3_2_TipoTransaccionesGetsYSets;

public class A21_OptimizedQuery {

    private A1_1_AyudanteBD dbHelper;
    private SQLiteDatabase db;
    private Context context;
    //private SQLiteDatabase sqliteDatabase_Abstracta; // v2

    // Constructor
    public A21_OptimizedQuery(Context context) {
        this.context = context;
        dbHelper = new A1_1_AyudanteBD(context, "balance", null, 1);
    }

    // Método base para manejo de conexión
    private SQLiteDatabase openDB() throws SQLException {
        if (db == null || !db.isOpen()) {
            db = dbHelper.getReadableDatabase();
        }
        return db;
    }

    private void closeDB() {
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    /**
     * Método unificado para consultas genéricas
     * Reemplaza a: consultarCuentasOrdenAscendente(), consultarCuentasConciliablesOrdenAscendente(),
     *             consultarCuentasPorNombreCuenta(), consultarDocumentosOrdenAscendente()
     */

    public boolean tablaExiste(String nombreTabla) {
        boolean existe = false;
        try {
            openDB();
            Cursor cursor = db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                    new String[]{nombreTabla}
            );
            existe = cursor != null && cursor.getCount() > 0;
            if (cursor != null) cursor.close();
        } catch (Exception e) {
            existe = false;
        } finally {
            closeDB();
        }
        return existe;
    }

    public <T> List<T> executeQuery(QueryBuilder queryBuilder, ResultMapper<T> mapper) {
        List<T> result = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            cursor = db.rawQuery(queryBuilder.build(), queryBuilder.getArgs());
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    T item = mapper.map(cursor);
                    if (item != null) result.add(item);
                } while (cursor.moveToNext());
            }
        } catch (android.database.sqlite.SQLiteException e) {
            // ✅ NUEVO: tabla no existe aún, retornar lista vacía sin crashear
            Log.w("A3OptimizedQuery", "Tabla no disponible: " + e.getMessage());
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return result;
    }

    /**
     * Método unificado para consultas de transacciones
     * Reemplaza a: queryTransactionsByAccountYFechaTipoTPDf(),
     *             queryTransactionsByAccountTipoT(),
     *             queryTransactionsByDocument()
     */
    public ArrayList<A3_2_TipoTransaccionesGetsYSets> consultarTransacciones(TransactionQueryBuilder builder) {
        ArrayList<A3_2_TipoTransaccionesGetsYSets> resultado = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            cursor = db.rawQuery(builder.build(), builder.getArgs());
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    resultado.add(mapTransactionFromCursor(cursor));
                } while (cursor.moveToNext());
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return resultado;
    }

    public ArrayList<A3_1_TipoCuentasGetsYSets> consultarCuentas(TransactionQueryBuilder builder) {
        ArrayList<A3_1_TipoCuentasGetsYSets> resultado = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            cursor = db.rawQuery(builder.build(), builder.getArgs());
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    resultado.add(mapCuentasFromCursor(cursor));
                } while (cursor.moveToNext());
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return resultado;
    }

// Implementacion en prueba fin
    /**
     * Método unificado para sumas y agregaciones
     * Reemplaza a: consultarSumaTransacciones(),
     *             consultarSumaValorTransaccionesPorCuentaEntreDosFechas(),
     *             consultarSumaCuentas()
     */
    public int consultarSuma(String whereClause, String[] whereArgs) {
        int suma = 0;
        Cursor cursor = null;
        try {
            openDB();
            //String query = "SELECT SUM(c5_Valor) FROM transacciones WHERE " + whereClause + "GROUP BY";
            String query = "SELECT SUM(c5_Valor) FROM transacciones WHERE " + whereClause;
            cursor = db.rawQuery(query, whereArgs);
            if (cursor.moveToFirst()) {
                suma = cursor.getInt(0);
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return suma;
    }

    // Método para obtener todas las sumas por cuenta
    //**Suma aparte positivos aparte negativos
    // ⭐ CAMBIO — v11 tanda 3 (parte D): "transacciones" pierde c10_Grupo1/c11_Grupo2 (ver
    // A1_1_AyudanteBD, migración v13) — se quitan del SELECT/GROUP BY (agruparían por columnas
    // que ya no existen) y se pasa "" literal al constructor en su lugar. Nota: este método no
    // tiene ningún llamador real hoy (su único wrapper,
    // A22_QueryManager.obtenerConsultaSumaPorSignoCuentaPorCuenta(), tampoco se usa en ninguna
    // pantalla) — se corrige de todas formas para que no quede como una trampa que reviente con
    // SQLiteException si algo lo llama en el futuro.
    public ArrayList<A3_2_TipoTransaccionesGetsYSets> obtenerSumaPorSignoCuentaPorCuenta() {
        ArrayList<A3_2_TipoTransaccionesGetsYSets> cuentasSumadas = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            // Consulta para obtener las cuentas y sus detalles
            // ⭐ CAMBIO (1-nov, BD v21, Fase D): el signo sale del valor (columna retirada).
            // ⭐ CAMBIO (1-nov, Fase E1): agrupa por cuenta_id; el nombre sale de la cuenta.
            String query = "SELECT COALESCE(c.Cuenta, '(sin cuenta)') AS c3_Cuenta, " +
                    "CASE WHEN t.c5_Valor < 0 THEN '-' ELSE '+' END AS c4_Signo, " +
                    "SUM(t.c5_Valor) AS suma FROM transacciones t " +
                    "LEFT JOIN cuentas c ON c.cuenta_id = t.cuenta_id " +
                    "GROUP BY t.cuenta_id, c4_Signo";
            cursor = db.rawQuery(query, null);

            while (cursor.moveToNext()) {
                String nombreCuenta = cursor.getString(cursor.getColumnIndex("c3_Cuenta"));
                String signo = cursor.getString(cursor.getColumnIndex("c4_Signo"));
                int suma = cursor.getInt(cursor.getColumnIndex("suma"));

                cuentasSumadas.add(new A3_2_TipoTransaccionesGetsYSets(nombreCuenta, signo, suma, "", ""));
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return cuentasSumadas;
    }

    // Método para obtener las sumas agrupadas por cuenta y campos adicionales

    public ArrayList<A3_2_TipoTransaccionesGetsYSets> obtenerSumaNetoCuentaPorCuenta() {
        ArrayList<A3_2_TipoTransaccionesGetsYSets> cuentasSumadas = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            // La agregación (SUM) sigue siendo SOLO por cuenta: una fila por
            // cuenta, siempre — eso es lo que evita que una misma cuenta
            // aparezca partida en el Informe.
            //
            // La clasificación (Grupo1/Grupo2) YA NO se lee de la copia
            // guardada en "transacciones" (que puede quedar desactualizada
            // si algún registro no se refrescó al modificar la cuenta — ver
            // guardarModificacion() en B12_DocumentPersistence). Se trae con
            // un LEFT JOIN a "cuentas", la tabla autoritativa que
            // históricamente no se ha visto con atributos corruptos. Así:
            //   a) cada cuenta muestra SIEMPRE una única clasificación
            //      confiable, sin necesidad de "adivinar" con MAX() cuál de
            //      varios valores en conflicto mostrar;
            //   b) la posibilidad de agrupar/leer el Informe por Grupo1 y
            //      Grupo2 como un balance financiero (activo/pasivo y luego
            //      categoría) queda intacta, porque estos campos se siguen
            //      entregando en cada fila — solo que ahora desde una
            //      fuente única y correcta en vez de un snapshot que puede
            //      desalinearse;
            //   c) se usa LEFT JOIN (no INNER JOIN) para que una cuenta que
            //      por alguna razón no aparezca en "cuentas" (p.ej. un
            //      nombre que no calza exactamente) siga siendo VISIBLE en
            //      el Informe con Grupo1/Grupo2 en blanco, en vez de
            //      desaparecer silenciosamente — eso también es una señal
            //      de auditoría.
            // Las transacciones cuya copia interna quedó desalineada frente
            // a "cuentas" se pueden revisar en detalle con el botón de
            // Auditoría de Clasificación (ver A11_AuditoriaClasificacionDialogo).
            //
            // ⭐ MODIFICADO — Fase 3 (parte D): el JOIN y el GROUP BY pasan de hacerse
            // por nombre (Cuenta = c3_Cuenta) a hacerse por cuenta_id, igual que ya se
            // hizo en la auditoría (parte C). Motivo: cuenta_id es el vínculo estable;
            // agrupar por nombre es lo que haría que, el día que exista renombrado
            // (Fase 4), una misma cuenta apareciera PARTIDA en dos filas del Informe
            // (una con el nombre viejo para las transacciones de antes, otra con el
            // nombre nuevo) — exactamente el síntoma que este método ya existe para
            // evitar. El nombre a mostrar ahora se toma de "cuentas" (el vigente), con
            // el propio c3_Cuenta como respaldo solo si el LEFT JOIN no encuentra la
            // cuenta (COALESCE). Con los datos de hoy (sin cuentas renombradas ni
            // huérfanas — ver verificación de la parte A) el resultado es idéntico al
            // que daba la versión anterior por nombre.
            // ⭐ CAMBIO — v11 tanda 3 (parte B): se agrega un segundo LEFT JOIN a "tipo_cuenta"
            // (por c.tipo_cuenta_id, ya resuelto arriba desde "cuentas") para traer también el
            // nombre de tipo_cuenta — es lo que ahora muestra el Informe en vez de Grupo1 (ver
            // D_F3_1_AdaptadorTransaccionesInformes).
            // ⭐ CAMBIO — v11 tanda 3 (parte D): c.Grupo1/c.Grupo2 se retiran del SELECT — la
            // columna ya no existe en "cuentas" (ver A1_1_AyudanteBD, migración v13). Se pasa ""
            // literal al constructor en su lugar; sin impacto visible, porque la parte B ya dejó
            // de mostrar estos 2 campos en el Informe (los reemplazó tipo_cuenta_nombre).
            // ⭐ CAMBIO (1-nov, BD v21, Fase D): signo del SALDO de la cuenta (antes, el de una
            // transacción cualquiera del grupo).
            // ⭐ CAMBIO (1-nov, Fase E1): el nombre sale solo de la cuenta (no de c3_Cuenta).
            String query = "SELECT COALESCE(c.Cuenta, '(sin cuenta)') AS c3_Cuenta, " +
                    "CASE WHEN SUM(t.c5_Valor) < 0 THEN '-' ELSE '+' END AS c4_Signo, " +
                    "SUM(t.c5_Valor) AS suma, " +
                    "tc.nombre AS tipo_cuenta_nombre, " +
                    "cl.nombre AS clase_nombre, cc.nombre AS clasificacion_nombre " +
                    "FROM transacciones t " +
                    "LEFT JOIN cuentas c ON c.cuenta_id = t.cuenta_id " +
                    "LEFT JOIN tipo_cuenta tc ON tc.tipo_cuenta_id = c.tipo_cuenta_id " +
                    "LEFT JOIN clasificacion_contable cc ON cc.clasificacion_id = tc.clasificacion_id " +
                    "LEFT JOIN clase_contable cl ON cl.clase_id = cc.clase_id " +
                    "GROUP BY t.cuenta_id " +
                    // ⭐ CAMBIO (31-oct, pedido de Jorge): orden de BALANCE GENERAL CLASIFICADO —
                    // clase (Activo, Pasivo, Patrimonio, …, en el orden sembrado), clasificación
                    // (corriente antes que no corriente), tipo de cuenta (orden del catálogo, que
                    // va de más a menos líquido) y, dentro de cada tipo, cuenta A-Z. Las cuentas
                    // sin tipo van al final, para que se noten como pendientes de clasificar.
                    "ORDER BY (tc.tipo_cuenta_id IS NULL), cl.clase_id, cc.clasificacion_id, " +
                    "tc.tipo_cuenta_id, COALESCE(c.Cuenta, '(sin cuenta)') COLLATE NOCASE";
            cursor = db.rawQuery(query, null);

            while (cursor.moveToNext()) {
                // Obtener los valores de cada columna
                String nombreCuenta = cursor.getString(cursor.getColumnIndex("c3_Cuenta"));
                String signo = cursor.getString(cursor.getColumnIndex("c4_Signo"));
                int suma = cursor.getInt(cursor.getColumnIndex("suma"));

                // Agregar a la lista como un objeto CuentaSuma
                A3_2_TipoTransaccionesGetsYSets item =
                        new A3_2_TipoTransaccionesGetsYSets(nombreCuenta, signo, suma, "", "");

                // ⭐ NUEVO — v11 tanda 3 (parte B).
                int indiceTipoCuentaNombre = cursor.getColumnIndex("tipo_cuenta_nombre");
                if (indiceTipoCuentaNombre != -1 && !cursor.isNull(indiceTipoCuentaNombre)) {
                    item.tipoTset_17TipoCuentaNombreMetodoEnA5(cursor.getString(indiceTipoCuentaNombre));
                }
                // ⭐ NUEVO (31-oct): clase y clasificación, para los subtotales del Informe.
                int indiceClase = cursor.getColumnIndex("clase_nombre");
                if (indiceClase != -1 && !cursor.isNull(indiceClase)) {
                    item.tipoT_18ClaseNombre_String = cursor.getString(indiceClase);
                }
                int indiceClasificacion = cursor.getColumnIndex("clasificacion_nombre");
                if (indiceClasificacion != -1 && !cursor.isNull(indiceClasificacion)) {
                    item.tipoT_19ClasificacionNombre_String = cursor.getString(indiceClasificacion);
                }

                cuentasSumadas.add(item);

            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return cuentasSumadas;
    }

    /**
     * Auditoría de clasificación: devuelve cada transacción cuyo tipo_cuenta_id
     * guardado (snapshot en "transacciones") ya NO coincide con el valor actual
     * en "cuentas" — la causa raíz de la duplicación que se veía antes en el
     * Informe. Cada fila trae ambos nombres de tipo_cuenta (el guardado en la
     * transacción y el correcto según "cuentas") para poder corregir el
     * registro puntual desde la app.
     *
     * Se usa "IS NOT" (en vez de "!=") para que también se detecten los
     * casos donde uno de los dos valores quedó vacío/nulo — con "!=" una
     * comparación contra NULL no se marca como diferente y el caso pasaría
     * desapercibido.
     *
     * ⭐ MODIFICADO — Fase 3 (parte C): el JOIN contra "cuentas" ahora se hace por
     * cuenta_id en vez de por nombre (Cuenta = c3_Cuenta). Motivo: cuenta_id es un
     * vínculo estable que no depende del texto, así que esta auditoría seguirá
     * funcionando igual el día que exista renombrado de cuentas (Fase 4) — un JOIN
     * por nombre dejaría de encontrar la cuenta en cuanto se renombrara. Con los
     * datos de hoy (ninguna cuenta se ha renombrado todavía) el resultado de esta
     * consulta es idéntico al que daba el JOIN por nombre — ver verificación pedida
     * en el reporte de este cambio.
     *
     * ⭐ MODIFICADO v11 — tanda 3 (parte C): se retira del todo la comparación por
     * Grupo1/Grupo2 (t.c10_Grupo1/c11_Grupo2 vs c.Grupo1/Grupo2) — desde esta
     * versión, transacciones y cuentas NUEVAS guardan "" en esas columnas (ver
     * B11_DocumentCalculator y F2_Cuentas.registrarNuevas()), así que esa
     * comparación empezaría a marcar como "desalineado" cualquier registro
     * nuevo sin que en realidad haya ningún problema. La comparación por
     * tipo_cuenta_id (agregada en v11, Fase 6) ya cumple el mismo propósito sin
     * depender de Grupo1/Grupo2 — queda como la única condición de esta
     * auditoría, tal como estaba previsto desde que se agregó (ver el
     * comentario de la migración v11 en A1_1_AyudanteBD).
     */
    public ArrayList<String[]> obtenerTransaccionesDesalineadas() {
        ArrayList<String[]> desalineadas = new ArrayList<>();
        Cursor cursor = null;
        try {
            openDB();
            // Se muestran los nombres de tipo_cuenta (vía LEFT JOIN, tolerante a NULL) para
            // que el diálogo de auditoría sea legible sin tener que interpretar el id a mano.
            // ⭐ CAMBIO (1-nov, Fase E1): nombre de la cuenta desde "cuentas", no c3_Cuenta.
            String query = "SELECT DISTINCT t.c1_Documento, t.c2_ItemDoc, c.Cuenta, t.c5_Valor, " +
                    "tcGuardado.nombre, tcActual.nombre " +
                    "FROM transacciones t " +
                    "JOIN cuentas c ON c.cuenta_id = t.cuenta_id " +
                    "LEFT JOIN tipo_cuenta tcGuardado ON tcGuardado.tipo_cuenta_id = t.tipo_cuenta_id " +
                    "LEFT JOIN tipo_cuenta tcActual ON tcActual.tipo_cuenta_id = c.tipo_cuenta_id " +
                    "WHERE t.tipo_cuenta_id IS NOT c.tipo_cuenta_id " +
                    "ORDER BY c.Cuenta, t.c1_Documento, t.c2_ItemDoc";
            cursor = db.rawQuery(query, null);

            while (cursor.moveToNext()) {
                desalineadas.add(new String[]{
                        cursor.getString(0), // c1_Documento
                        cursor.getString(1), // c2_ItemDoc
                        cursor.getString(2), // c3_Cuenta
                        A1BASES.A54_Dinero.texto(cursor.getLong(3)), // c5_Valor (⭐ v48)
                        cursor.getString(4), // tipo_cuenta guardado en la transacción (nombre)
                        cursor.getString(5)  // tipo_cuenta correcto (según cuentas, nombre)
                });
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return desalineadas;
    }

    // Clases auxiliares
    public static class QueryBuilder {
        private StringBuilder query = new StringBuilder();
        private ArrayList<String> args = new ArrayList<>();

        public QueryBuilder select(String... columns) {
            query.append("SELECT ");
            if (columns.length == 0) {
                query.append("* ");
            } else {
                query.append(String.join(", ", columns)).append(" ");
            }
            return this;
        }

        public QueryBuilder from(String table) {
            query.append("FROM ").append(table).append(" ");
            return this;
        }

        public QueryBuilder where(String condition, String... args) {
            query.append("WHERE ").append(condition).append(" ");
            for (String arg : args) {
                this.args.add(arg);
            }
            return this;
        }

        public QueryBuilder orderBy(String column, boolean asc) {
            query.append("ORDER BY ").append(column);
            query.append(asc ? " ASC" : " DESC");
            return this;
        }

        // Agregando el método limit corregido
        public QueryBuilder limit(int limit) {
            query.append(" LIMIT ").append(limit).append(" ");
            return this;
        }

        public String build() {
            return query.toString();
        }

        public String[] getArgs() {
            return args.toArray(new String[0]);
        }
    }

    public static class TransactionQueryBuilder extends QueryBuilder {
        public TransactionQueryBuilder porCuenta(String cuenta) {
            // ⭐ CAMBIO (1-nov, Fase E1): por cuenta_id (sin llamadores hoy).
            return (TransactionQueryBuilder) where(
                    "transacciones.cuenta_id IN (SELECT cuenta_id FROM cuentas WHERE Cuenta LIKE ?)", cuenta);
        }

        public TransactionQueryBuilder entreFechas(int fecha1, int fecha2) {
            return (TransactionQueryBuilder) where(
                    "c8_FechaInicial >= ? AND c8_FechaInicial <= ?",
                    String.valueOf(fecha1), String.valueOf(fecha2)
            );
        }
    }

    public interface ResultMapper<T> {
        T map(Cursor cursor);
    }

    // Métodos auxiliares de mapeo
    // ⭐ CORRECCIÓN — Fase 4 (parte C): este mapeo por posición (0..12) cubre exactamente las 13
    // columnas c1..c13 de "transacciones" en su orden de siempre — eso sigue funcionando bien.
    // Pero el SELECT * de quien llama a este mapeo (consultarTransacciones) también trae
    // cuenta_id (la columna agregada en la Fase 1, al final de la tabla) y este método nunca la
    // leía: por eso los respaldos/exportaciones a CSV que pasan por aquí (A5_1_BackupManager)
    // venían sin cuenta_id. Se agrega con un set() después de construir, igual que ya se hace
    // en B11_DocumentCalculator, sin tocar el constructor de 13 parámetros.
    // ⭐ CAMBIO — v11 tanda 3 (parte D): "transacciones" pierde las columnas c10_Grupo1/c11_Grupo2
    // (ver A1_1_AyudanteBD, migración v13) — el SELECT * de quien llama a este mapeo ahora trae
    // solo 11 columnas c1..c13 (sin las 2 retiradas), así que c12_ColumnaDisponible/
    // c13_ColumnaDisponible se recorren 2 posiciones a la izquierda (9,10 en vez de 11,12). El
    // constructor de 13 parámetros no cambia (el modelo Java conserva los campos Grupo1/Grupo2,
    // ver A3_2_TipoTransaccionesGetsYSets) — simplemente se le pasa "" en vez de leerlos del
    // cursor, igual que ya se hace desde parte C para las transacciones NUEVAS.
    // ⭐ CAMBIO (31-oct, paso 4 / Fase A, con Jorge): las 13 columnas c1..c13 se leen POR
    // NOMBRE, no por posición. Con la lectura por posición, retirar cualquier columna de
    // "transacciones" corría todas las demás y la app leía datos equivocados sin dar error (ya
    // pasó al retirar Grupo1/Grupo2 en la v13). Mismo resultado que antes con el esquema de hoy.
    // Si una columna no viene en el cursor (por ejemplo, porque se retiró), se usa "" / 0.
    // Búsqueda sin distinguir mayúsculas (SQLite no las distingue en nombres de columna, pero
    // Cursor.getColumnIndex sí), por si alguna migración antigua dejó otra grafía.
    private static int indicePorNombre(Cursor cursor, String columna) {
        String[] nombres = cursor.getColumnNames();
        for (int i = 0; i < nombres.length; i++) {
            if (nombres[i].equalsIgnoreCase(columna)) return i;
        }
        return -1;
    }

    private static String textoPorNombre(Cursor cursor, String columna) {
        int indice = indicePorNombre(cursor, columna);
        return indice == -1 ? "" : cursor.getString(indice);
    }

    private static int enteroPorNombre(Cursor cursor, String columna) {
        int indice = indicePorNombre(cursor, columna);
        return indice == -1 ? 0 : cursor.getInt(indice);
    }

    private A3_2_TipoTransaccionesGetsYSets mapTransactionFromCursor(Cursor cursor) {
        A3_2_TipoTransaccionesGetsYSets item = new A3_2_TipoTransaccionesGetsYSets(
                textoPorNombre(cursor, "c1_Documento"),
                textoPorNombre(cursor, "c2_ItemDoc"),
                // ⭐ CAMBIO (1-nov, Fase E1): el nombre sale de la cuenta (alias cuenta_nombre de
                // A22), no de transacciones.c3_Cuenta.
                // (BD v22: c3_Cuenta ya no existe en "transacciones").
                textoPorNombre(cursor, "cuenta_nombre"),
                textoPorNombre(cursor, "c4_Signo"),
                enteroPorNombre(cursor, "c5_Valor"),
                textoPorNombre(cursor, "c6_Descripcion"),
                textoPorNombre(cursor, "c7_FechaYHora"),
                enteroPorNombre(cursor, "c8_FechaInicial"),
                textoPorNombre(cursor, "c9_FechaModificacion"),
                "",                    // Grupo1 — retirado v13
                "",                    // Grupo2 — retirado v13
                textoPorNombre(cursor, "c12_ColumnaDisponible"),
                textoPorNombre(cursor, "c13_ColumnaDisponible")
        );
        int indiceCuentaId = cursor.getColumnIndex("cuenta_id");
        if (indiceCuentaId != -1 && !cursor.isNull(indiceCuentaId)) {
            item.tipoTset_14CuentaIdMetodoEnA5(cursor.getLong(indiceCuentaId));
        }
        // ⭐ NUEVO v8 — Fase 5: transaccion_id (agregado al final de "transacciones", igual que
        // cuenta_id en la Fase 1), leído por nombre por la misma razón que cuenta_id arriba: el
        // mapeo de las 13 columnas c1..c13 es por posición fija, así que cualquier columna nueva
        // debe leerse aparte, por nombre, para no desalinear ese mapeo.
        int indiceTransaccionId = cursor.getColumnIndex("transaccion_id");
        if (indiceTransaccionId != -1 && !cursor.isNull(indiceTransaccionId)) {
            item.tipoTset_15TransaccionIdMetodoEnA5(cursor.getLong(indiceTransaccionId));
        }
        // ⭐ NUEVO v11 — Fase 6 (parte C): tipo_cuenta_id (agregado al final de "transacciones",
        // igual que cuenta_id/transaccion_id arriba), leído por nombre por la misma razón: no
        // desalinear el mapeo posicional de c1..c13. Necesario para que un documento cargado
        // para editar/usar como plantilla conserve, en memoria, la foto de clasificación tal
        // como está guardada — y no se pierda al volver a insertarse (ver
        // B12_DocumentPersistence.baseParaGuardarEnLaEnBDConListaDocumento).
        int indiceTipoCuentaIdTransaccion = cursor.getColumnIndex("tipo_cuenta_id");
        if (indiceTipoCuentaIdTransaccion != -1 && !cursor.isNull(indiceTipoCuentaIdTransaccion)) {
            item.tipoTset_16TipoCuentaIdMetodoEnA5(cursor.getLong(indiceTipoCuentaIdTransaccion));
        }
        // ⭐ NUEVO — v11 tanda 3 (parte B): nombre de tipo_cuenta, si el SELECT que llamó a este
        // mapeo trae el JOIN a "tipo_cuenta" (ver A22_QueryManager — queryAllTransactions(),
        // queryTransactionsByDocument(), queryTransactionsByAccount(),
        // queryFilteredTransactionsByAccountAndDateRange()). Ausente/NULL si el SELECT no lo
        // trae (p.ej. otros usos futuros de este mismo mapeo) — no rompe nada.
        int indiceTipoCuentaNombre = cursor.getColumnIndex("tipo_cuenta_nombre");
        if (indiceTipoCuentaNombre != -1 && !cursor.isNull(indiceTipoCuentaNombre)) {
            item.tipoTset_17TipoCuentaNombreMetodoEnA5(cursor.getString(indiceTipoCuentaNombre));
        }
        // ⭐ NUEVO — v12 tanda 3 (segundo fix, 29-sep, a pedido de Jorge): con_inventario de la
        // cuenta, si el SELECT que llamó a este mapeo trae el JOIN a "cuentas" (ver
        // A22_QueryManager.SELECT_TRANSACCIONES_CON_TIPO_CUENTA/FROM_TRANSACCIONES_CON_TIPO_CUENTA).
        // Mismo criterio que tipo_cuenta_nombre arriba: ausente/NULL si el SELECT no lo trae.
        int indiceConInventario = cursor.getColumnIndex("con_inventario");
        if (indiceConInventario != -1 && !cursor.isNull(indiceConInventario)) {
            item.tipoTset_18ConInventarioMetodoEnA5(cursor.getInt(indiceConInventario) != 0);
        }
        // ⭐ NUEVO — v12 tanda 4: item_id/unidades/precio_unitario de transacciones_inventario,
        // si el SELECT que llamó a este mapeo trae el JOIN a esa tabla (ver
        // A22_QueryManager.SELECT_TRANSACCIONES_CON_TIPO_CUENTA/FROM_TRANSACCIONES_CON_TIPO_CUENTA).
        // NULL en los 3 si la transacción no es de una cuenta con inventario — mismo criterio
        // que tipo_cuenta_nombre/con_inventario arriba. Necesario para que un documento con
        // ítems de inventario, cargado para editar/usar como plantilla, conserve ese detalle
        // (ver B12_DocumentPersistence.baseParaGuardarEnLaEnBDConListaDocumento).
        int indiceItemInventarioId = cursor.getColumnIndex("item_id");
        if (indiceItemInventarioId != -1 && !cursor.isNull(indiceItemInventarioId)) {
            item.tipoTset_19ItemInventarioIdMetodoEnA5(cursor.getLong(indiceItemInventarioId));
        }
        int indiceUnidadesInventario = cursor.getColumnIndex("unidades");
        if (indiceUnidadesInventario != -1 && !cursor.isNull(indiceUnidadesInventario)) {
            item.tipoTset_20UnidadesInventarioMetodoEnA5(cursor.getLong(indiceUnidadesInventario));
        }
        // ⭐ REDISEÑO v15: precio_unitario puede traer hasta 3 decimales — se lee como double
        // (antes getLong) — ver A12_InventarioHelper para el detalle completo.
        int indicePrecioUnitarioInventario = cursor.getColumnIndex("precio_unitario");
        if (indicePrecioUnitarioInventario != -1 && !cursor.isNull(indicePrecioUnitarioInventario)) {
            item.tipoTset_21PrecioUnitarioInventarioMetodoEnA5(cursor.getDouble(indicePrecioUnitarioInventario));
        }
        return item;
    }

    // Métodos auxiliares de mapeo
    // ⭐ CORRECCIÓN — Fase 4 (parte C): mismo problema que en mapTransactionFromCursor, pero
    // para "cuentas": el SELECT * de quien llama a este mapeo (consultarCuentas) ya trae
    // cuenta_id, codigo_cuenta y Cerrable (agregadas en las Fases 1 y 4), y este método nunca las
    // leía — por eso el respaldo de cuentas a CSV las omitía. Se agregan con set() después de
    // construir, sin tocar el constructor de 5 parámetros.
    // ⭐ CAMBIO — v11 tanda 3 (parte D): "cuentas" pierde las columnas Grupo1/Grupo2 (ver
    // A1_1_AyudanteBD, migración v13) — el SELECT * de quien llama a este mapeo ahora trae solo
    // 3 columnas propias (Item, Cuenta, Fecha) en vez de 5, así que Fecha se recorre 2 posiciones
    // a la izquierda (columna 2 en vez de 4). El constructor de 5 parámetros no cambia (el
    // modelo Java conserva los campos Grupo1/Grupo2) — se le pasa "" en vez de leerlos del
    // cursor, igual que ya se hace desde parte C para las cuentas NUEVAS.
    private A3_1_TipoCuentasGetsYSets mapCuentasFromCursor(Cursor cursor) {
        A3_1_TipoCuentasGetsYSets item = new A3_1_TipoCuentasGetsYSets(
                cursor.getString(0),  // Item
                cursor.getString(1),  // Cuenta
                "",                    // Grupo1 — retirado v13 (antes columna 2)
                "",                    // Grupo2 — retirado v13 (antes columna 3)
                cursor.getString(2)   // Fecha (antes columna 4)

        );
        int indiceCuentaId = cursor.getColumnIndex("cuenta_id");
        if (indiceCuentaId != -1 && !cursor.isNull(indiceCuentaId)) {
            item.tipoTsetCuenta_6CuentaId(cursor.getLong(indiceCuentaId));
        }
        int indiceCodigoCuenta = cursor.getColumnIndex("codigo_cuenta");
        if (indiceCodigoCuenta != -1) {
            item.tipoTsetCuenta_7CodigoCuenta(cursor.getString(indiceCodigoCuenta));
        }
        int indiceCerrable = cursor.getColumnIndex("Cerrable");
        if (indiceCerrable != -1) {
            // ⭐ CAMBIO (31-oct, BD v18): 0/1 en la base → "Cerrable"/null hacia afuera (CSV, UI).
            item.tipoTsetCuenta_8Cerrable(!cursor.isNull(indiceCerrable)
                    && cursor.getInt(indiceCerrable) == 1 ? "Cerrable" : null);
        }
        // ⭐ NUEVO v10 — Fase 6 (parte B): tipo_cuenta_id (de la v9) y cuenta_seguimiento (de esta
        // versión), mismo criterio aditivo que cuenta_id/codigo_cuenta/Cerrable arriba.
        int indiceTipoCuentaId = cursor.getColumnIndex("tipo_cuenta_id");
        if (indiceTipoCuentaId != -1 && !cursor.isNull(indiceTipoCuentaId)) {
            item.tipoTsetCuenta_9TipoCuentaId(cursor.getLong(indiceTipoCuentaId));
        }
        int indiceCuentaSeguimiento = cursor.getColumnIndex("cuenta_seguimiento");
        if (indiceCuentaSeguimiento != -1 && !cursor.isNull(indiceCuentaSeguimiento)) {
            item.tipoTsetCuenta_10CuentaSeguimiento(cursor.getInt(indiceCuentaSeguimiento) == 1);
        }
        // ⭐ NUEVO — v11 tanda 3 (parte A): conciliable (de la migración v12), mismo criterio
        // aditivo que Cerrable arriba (String "Conciliable" o NULL, no booleano).
        int indiceConciliable = cursor.getColumnIndex("conciliable");
        if (indiceConciliable != -1) {
            item.tipoTsetCuenta_11Conciliable(!cursor.isNull(indiceConciliable)
                    && cursor.getInt(indiceConciliable) == 1 ? "Conciliable" : null);
        }
        // ⭐ NUEVO — v11 tanda 3 (parte D): nombre de tipo_cuenta, si el SELECT que llamó a este
        // mapeo trae el JOIN a "tipo_cuenta" (ver A22_QueryManager.queryAllAccounts()). Mismo
        // criterio que tipo_cuenta_nombre en mapTransactionFromCursor — ausente/NULL si el
        // SELECT no lo trae, no rompe nada.
        int indiceTipoCuentaNombreCuenta = cursor.getColumnIndex("tipo_cuenta_nombre");
        if (indiceTipoCuentaNombreCuenta != -1 && !cursor.isNull(indiceTipoCuentaNombreCuenta)) {
            item.tipoTsetCuenta_12TipoCuentaNombre(cursor.getString(indiceTipoCuentaNombreCuenta));
        }
        // ⭐ NUEVO — v12 tanda 3 (a pedido de Jorge, 28-sep): con_inventario (de la migración
        // v14 / tanda 1), mismo criterio aditivo que cuenta_seguimiento arriba (INTEGER 0/1 →
        // Boolean). Sin esto, el respaldo de cuentas a CSV (A5_1_BackupManager) no podía
        // incluir esta columna aunque el SELECT * ya la trajera del cursor.
        int indiceConInventario = cursor.getColumnIndex("con_inventario");
        if (indiceConInventario != -1 && !cursor.isNull(indiceConInventario)) {
            item.tipoTsetCuenta_13ConInventario(cursor.getInt(indiceConInventario) == 1);
        }
        // ⭐ NUEVO (3-nov, BD v24, renta R1): renglón de renta (código, por el JOIN de
        // A22_QueryManager.queryAllAccounts()), entidad y tipo de soporte.
        int indiceRenglon = cursor.getColumnIndex("renglon_renta_codigo");
        if (indiceRenglon != -1 && !cursor.isNull(indiceRenglon)) {
            item.tipoTsetCuenta_14RenglonRentaCodigo(cursor.getString(indiceRenglon));
        }
        int indiceEntidad = cursor.getColumnIndex("entidad");
        if (indiceEntidad != -1 && !cursor.isNull(indiceEntidad)) {
            item.tipoTsetCuenta_15Entidad(cursor.getString(indiceEntidad));
        }
        int indiceTipoSoporte = cursor.getColumnIndex("tipo_soporte");
        if (indiceTipoSoporte != -1 && !cursor.isNull(indiceTipoSoporte)) {
            item.tipoTsetCuenta_16TipoSoporte(cursor.getString(indiceTipoSoporte));
        }
        return item;
    }

    /**
     * ⭐ NUEVO v10 — Fase 6 (parte B): suma transacciones filtrando por clasificacion_contable
     * (p.ej. "Activo corriente", "Pasivo corriente") en vez del texto libre Grupo1/Grupo2 que
     * usaba F5_1_Indicadores. Se une transacciones → cuentas (por cuenta_id, el vínculo estable,
     * igual que obtenerSumaNetoCuentaPorCuenta) → tipo_cuenta → clasificacion_contable, y se
     * filtra por el nombre exacto de la clasificación — sin substrings ni variantes de texto.
     * Devuelve 0 si no hay ninguna transacción que califique (mismo comportamiento que
     * consultarSuma con SUM sobre cero filas).
     */
    public int consultarSumaPorClasificacionContable(String nombreClasificacion) {
        int suma = 0;
        Cursor cursor = null;
        try {
            openDB();
            String query = "SELECT SUM(t.c5_Valor) " +
                    "FROM transacciones t " +
                    "JOIN cuentas c ON c.cuenta_id = t.cuenta_id " +
                    "JOIN tipo_cuenta tc ON tc.tipo_cuenta_id = c.tipo_cuenta_id " +
                    "JOIN clasificacion_contable cc ON cc.clasificacion_id = tc.clasificacion_id " +
                    "WHERE cc.nombre = ?";
            cursor = db.rawQuery(query, new String[]{nombreClasificacion});
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                suma = cursor.getInt(0);
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return suma;
    }

    /**
     * ⭐ NUEVO v10 — Fase 6 (parte B): ubica la cuenta marcada como "cuenta_seguimiento" (ver
     * A1_1_AyudanteBD, migración v10) — reemplaza el nombre fijo "CxC Enrique" que tenían
     * hardcodeado F5_1_Indicadores/F5_3_GraficasIndicadores. Devuelve null si ninguna cuenta está
     * marcada (dispositivo nuevo, o el usuario nunca marcó una) — quien llame debe tolerar ese
     * caso sin caerse, mostrando el panel de Indicadores vacío en vez de un error.
     */
    public String obtenerNombreCuentaSeguimiento() {
        String nombreCuenta = null;
        Cursor cursor = null;
        try {
            openDB();
            cursor = db.rawQuery(
                    "SELECT Cuenta FROM cuentas WHERE cuenta_seguimiento = 1 LIMIT 1", null);
            if (cursor.moveToFirst()) {
                nombreCuenta = cursor.getString(0);
            }
        } finally {
            if (cursor != null) cursor.close();
            closeDB();
        }
        return nombreCuenta;
    }
}
