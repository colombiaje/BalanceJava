package A1BASES;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ⭐ NUEVO (29-nov, Jorge, fase 1): ⚖ Conciliación de cuentas contra el banco o la plataforma.
 * Ciclo: comparar → detectar → registrar o corregir en F1 → volver a comparar → cerrar.
 *  - Lista: las cuentas que se han conciliado alguna vez (＋ agrega cualquier cuenta).
 *  - Conciliar: fecha de corte y saldo del banco en pesos corrientes (sin signo; la app le pone
 *    el de la naturaleza de la cuenta, ± lo invierte) → miles, mitad hacia arriba. Libros = suma
 *    algebraica de las líneas hasta el corte. Se ven solo las líneas posteriores al último cuadre,
 *    con ✓ que se guardan. Tocar una línea abre su documento en F1; ＋ Registrar abre F1 nuevo.
 *  - Cerrar: "Conciliada" (diferencia 0 o ±1 por redondeo) o "Con diferencia" (causa externa).
 *    La fila de la cuenta se sobrescribe y los ✓ se borran. Sin historial (decisión de Jorge).
 * Tablas en A1_1_AyudanteBD.asegurarConciliacion (BD v35).
 */
public final class A41_Conciliacion {

    /** Lo que A41 no hace por sí misma: navegar a F1 (lo resuelve quien la abre, hoy F2). */
    public interface Acciones {
        void abrirDocumento(String documento);
        void nuevoDocumento();
    }

    private A41_Conciliacion() { }

    private static final String T = A1_1_AyudanteBD.TABLE_CONCILIACION;
    private static final String M = A1_1_AyudanteBD.TABLE_CONCILIACION_MARCAS;
    private static final String FECHA = A12_InventarioHelper.SQL_FECHA_LINEA; // usa el alias t
    /** Diferencia (en miles) que se acepta como redondeo. */
    private static final long TOLERANCIA = 1;

    /** Una sola conexión para A41 (evita abrir una por cada consulta). */
    private static A1_1_AyudanteBD ayudante;

    private static synchronized SQLiteDatabase abrir(Context ctx) {
        if (ayudante == null) {
            ayudante = new A1_1_AyudanteBD(ctx.getApplicationContext(), A1_1_AyudanteBD.balanceSqlite_String_PSF,
                    null, A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        }
        return ayudante.getWritableDatabase();
    }

    // ─────────────────────────────────────────────
    //  Cálculos (sin interfaz)
    // ─────────────────────────────────────────────

    /** (30-nov) Saldo del banco ya escrito: no vacío y, si redondea a 0 mil, que sea un 0 exacto. */
    static boolean bancoEscrito(Long pesos) {
        return pesos != null && (pesos == 0 || aMiles(pesos) != 0);
    }

    /** Pesos corrientes → miles, al mil más cercano con la mitad hacia arriba (10.500 → 11). */
    static long aMiles(long pesosSinSigno) {
        return (Math.abs(pesosSinSigno) + 500) / 1000;
    }

    static long libros(SQLiteDatabase db, long cuentaId, int corte) {
        try (Cursor c = db.rawQuery("SELECT IFNULL(SUM(t.c5_Valor), 0) FROM transacciones t"
                + " WHERE t.cuenta_id = ? AND " + FECHA + " <= " + corte,
                new String[]{String.valueOf(cuentaId)})) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    private static int lineasDespuesDelCorte(SQLiteDatabase db, long cuentaId, int corte) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM transacciones t WHERE t.cuenta_id = ? AND "
                + FECHA + " > " + corte, new String[]{String.valueOf(cuentaId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** 1 si la cuenta es de naturaleza deudora (o no tiene tipo), -1 si es acreedora. */
    private static int signoNatural(SQLiteDatabase db, long cuentaId) {
        try (Cursor c = db.rawQuery("SELECT IFNULL(tc.naturaleza_normal, '') FROM cuentas cu"
                + " LEFT JOIN " + A1_1_AyudanteBD.TABLE_TIPO_CUENTA + " tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id"
                + " WHERE cu.cuenta_id = ?", new String[]{String.valueOf(cuentaId)})) {
            return c.moveToFirst() && "ACREEDORA".equalsIgnoreCase(c.getString(0).trim()) ? -1 : 1;
        }
    }

    static class Estado {
        long cuentaId;
        String cuenta;
        Integer fechaUltima;       // null = nunca conciliada
        long bancoUltimo, librosUltimo, diferenciaAceptada;
        int corte;                 // AAAAMMDD
        Long bancoPesos;           // null = sin escribir
        int signo;
        boolean cerrada;           // ya se confirmó el cierre: no volver a guardar "en curso"
    }

    private static Estado leerEstado(SQLiteDatabase db, long cuentaId, String cuenta) {
        Estado e = new Estado();
        e.cuentaId = cuentaId;
        e.cuenta = cuenta;
        e.signo = signoNatural(db, cuentaId);
        e.corte = hoy();
        try (Cursor c = db.rawQuery("SELECT fecha_ultima, IFNULL(banco_ultimo, 0), IFNULL(libros_ultimo, 0),"
                + " diferencia_aceptada, en_curso_corte, en_curso_banco_pesos, en_curso_signo FROM " + T
                + " WHERE cuenta_id = ?", new String[]{String.valueOf(cuentaId)})) {
            if (c.moveToFirst()) {
                e.fechaUltima = c.isNull(0) ? null : c.getInt(0);
                e.bancoUltimo = c.getLong(1);
                e.librosUltimo = c.getLong(2);
                e.diferenciaAceptada = c.getLong(3);
                if (!c.isNull(4)) e.corte = c.getInt(4);
                e.bancoPesos = c.isNull(5) ? null : c.getLong(5);
                if (!c.isNull(6)) e.signo = c.getInt(6) < 0 ? -1 : 1;
            }
        }
        return e;
    }

    private static void asegurarFila(SQLiteDatabase db, long cuentaId) {
        db.execSQL("INSERT OR IGNORE INTO " + T + " (cuenta_id) VALUES (?)", new Object[]{cuentaId});
    }

    private static void guardarEnCurso(SQLiteDatabase db, Estado e) {
        // ⭐ (29-nov) al cerrar la ventana el teclado puede entregar el texto otra vez y disparar
        // el TextWatcher: después del cierre no se escribe nada.
        if (e.cerrada) return;
        asegurarFila(db, e.cuentaId);
        db.execSQL("UPDATE " + T + " SET en_curso_corte = ?, en_curso_banco_pesos = ?, en_curso_signo = ?"
                + " WHERE cuenta_id = ?", new Object[]{e.corte, e.bancoPesos, e.signo, e.cuentaId});
    }

    /** Cierra la conciliación: sobrescribe el último cuadre, limpia lo en curso y borra los ✓. */
    /**
     * ⭐ (29-nov, bug de Jorge: "conciliada" no quedaba guardada) Reintenta si la base está
     * ocupada (p. ej. el respaldo automático que corre después de guardar en F1) y verifica
     * releyendo la fila. Lanza excepción con el detalle si no quedó guardada.
     */
    private static void cerrarVerificado(SQLiteDatabase db, Estado e, long banco, long libros) throws Exception {
        Exception ultimo = null;
        for (int intento = 1; intento <= 5; intento++) {
            try {
                cerrar(db, e, banco, libros);
                ultimo = null;
                break;
            } catch (android.database.sqlite.SQLiteDatabaseLockedException ex) {
                ultimo = ex;
                Thread.sleep(300L * intento);
            }
        }
        if (ultimo != null) throw new IllegalStateException("la base siguió ocupada: " + ultimo.getMessage(), ultimo);
        try (Cursor c = db.rawQuery("SELECT fecha_ultima, en_curso_corte FROM " + T + " WHERE cuenta_id = ?",
                new String[]{String.valueOf(e.cuentaId)})) {
            if (!c.moveToFirst()) throw new IllegalStateException("no existe la fila de la cuenta " + e.cuentaId);
            if (c.isNull(0) || c.getInt(0) != e.corte) {
                throw new IllegalStateException("la fecha del cuadre no quedó guardada (leída: "
                        + (c.isNull(0) ? "vacía" : c.getInt(0)) + ")");
            }
        }
    }

    private static void cerrar(SQLiteDatabase db, Estado e, long banco, long libros) {
        db.beginTransaction();
        try {
            asegurarFila(db, e.cuentaId);
            String ahora = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new java.util.Date());
            db.execSQL("UPDATE " + T + " SET fecha_ultima = ?, banco_ultimo = ?, libros_ultimo = ?,"
                    + " diferencia_aceptada = ?, fecha_registro = ?, en_curso_corte = NULL,"
                    + " en_curso_banco_pesos = NULL, en_curso_signo = NULL WHERE cuenta_id = ?",
                    new Object[]{e.corte, banco, libros, libros - banco, ahora, e.cuentaId});
            db.delete(M, "cuenta_id = ?", new String[]{String.valueOf(e.cuentaId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    static class Linea {
        String documento, item, descripcion;
        long valor;
        int fecha;
        boolean marcada;
        String pista; // ⭐ (30-nov, fase 3) c1/c2/c3, o null
    }

    // ─────────────────────────────────────────────
    //  ⭐ (30-nov, Jorge, fase 3) Ayudas para hallar la diferencia (libros − banco), solo entre
    //  las líneas SIN ✓ (las marcadas ya se verificaron contra el extracto):
    //   c1: la línea vale exactamente la diferencia → registrada de más (o duplicada).
    //   c2: la línea vale la mitad de la diferencia → registrada con el signo cambiado.
    //   c3: corrigiéndola por la diferencia quedan las mismas cifras con dos vecinas
    //       intercambiadas (p. ej. 52 por 25) → error de digitación. Toda transposición deja
    //       una diferencia divisible por 9.
    // ─────────────────────────────────────────────
    static String pistaPara(long valor, long dif) {
        if (dif == 0) return null;
        if (valor == dif) return "c1: vale la diferencia (¿registrada de más o duplicada?)";
        if (dif % 2 == 0 && valor == dif / 2) return "c2: vale la mitad de la diferencia (¿signo cambiado?)";
        if (Math.abs(dif) % 9 == 0) {
            long correcto = valor - dif;
            if (Long.signum(correcto) == Long.signum(valor) && esTransposicion(Math.abs(valor), Math.abs(correcto))) {
                return "c3: ¿cifras intercambiadas? debería ser $ " + correcto;
            }
        }
        return null;
    }

    /** true si a y b tienen las mismas cifras salvo dos vecinas intercambiadas. */
    static boolean esTransposicion(long a, long b) {
        String x = Long.toString(a), y = Long.toString(b);
        if (x.length() != y.length() || x.equals(y)) return false;
        for (int i = 0; i + 1 < x.length(); i++) {
            if (x.charAt(i) != y.charAt(i)) {
                return x.charAt(i) == y.charAt(i + 1) && x.charAt(i + 1) == y.charAt(i)
                        && x.substring(i + 2).equals(y.substring(i + 2));
            }
        }
        return false;
    }

    // ─────────────────────────────────────────────
    //  ⭐ (2-dic, Jorge) Ventana de líneas. Ya no todo el periodo: lo anterior quedó conciliado y
    //  sus líneas dispersaban las pistas c1/c2/c3. Dos ventanas:
    //   0 = desde el último cuadre (incluye el día del cuadre) hasta el corte;
    //   1 = el último mes hasta el corte.
    //  Solo cambia lo que se ve y dónde se buscan pistas; Libros sigue siendo el saldo completo.
    // ─────────────────────────────────────────────
    private static int ventana = 0;

    /** Fecha (AAAAMMDD) desde la cual se ven líneas: se muestran las de fecha &gt; este valor. */
    private static int desdeVentana(Estado e) {
        if (ventana == 0 && e.fechaUltima != null) return e.fechaUltima - 1;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(e.corte / 10000, (e.corte / 100) % 100 - 1, e.corte % 100);
        c.add(java.util.Calendar.MONTH, -1);
        return c.get(java.util.Calendar.YEAR) * 10000 + (c.get(java.util.Calendar.MONTH) + 1) * 100
                + c.get(java.util.Calendar.DAY_OF_MONTH);
    }

    /** Líneas de la ventana elegida y hasta el corte, con su ✓ guardado. */
    private static List<Linea> lineas(SQLiteDatabase db, Estado e) {
        List<Linea> l = new ArrayList<>();
        int desde = desdeVentana(e);
        try (Cursor c = db.rawQuery("SELECT t.c1_Documento, t.c2_ItemDoc, IFNULL(t.c5_Valor, 0), IFNULL(t.c6_Descripcion, ''), "
                + FECHA + " AS f, (m.cuenta_id IS NOT NULL) FROM transacciones t"
                + " LEFT JOIN " + M + " m ON m.cuenta_id = t.cuenta_id AND m.c1_Documento = t.c1_Documento"
                + " AND m.c2_ItemDoc = t.c2_ItemDoc AND m.c5_Valor = t.c5_Valor"
                + " WHERE t.cuenta_id = ? AND " + FECHA + " > " + desde + " AND " + FECHA + " <= " + e.corte
                + " ORDER BY f DESC, CAST(t.c1_Documento AS INTEGER) DESC, CAST(t.c2_ItemDoc AS INTEGER)",
                new String[]{String.valueOf(e.cuentaId)})) {
            while (c.moveToNext()) {
                Linea li = new Linea();
                li.documento = c.getString(0);
                li.item = c.getString(1);
                li.valor = c.getLong(2);
                li.descripcion = c.getString(3);
                li.fecha = c.getInt(4);
                li.marcada = c.getInt(5) == 1;
                l.add(li);
            }
        }
        return l;
    }

    private static void marcar(SQLiteDatabase db, long cuentaId, Linea li, boolean si) {
        if (si) {
            db.execSQL("INSERT OR IGNORE INTO " + M + " (cuenta_id, c1_Documento, c2_ItemDoc, c5_Valor) VALUES (?, ?, ?, ?)",
                    new Object[]{cuentaId, li.documento, li.item, li.valor});
        } else {
            db.delete(M, "cuenta_id = ? AND c1_Documento = ? AND c2_ItemDoc = ? AND c5_Valor = ?",
                    new String[]{String.valueOf(cuentaId), li.documento, li.item, String.valueOf(li.valor)});
        }
    }

    // ─────────────────────────────────────────────
    //  Pantalla 1: lista de cuentas
    // ─────────────────────────────────────────────

    public static void mostrar(Context ctx, Acciones acciones) {
        SQLiteDatabase db = abrir(ctx);
        List<Object[]> filas = new ArrayList<>(); // cuenta_id, Cuenta, fecha_ultima, dif, en_curso_corte
        try (Cursor c = db.rawQuery("SELECT k.cuenta_id, cu.Cuenta, k.fecha_ultima, k.diferencia_aceptada, k.en_curso_corte"
                + " FROM " + T + " k JOIN cuentas cu ON cu.cuenta_id = k.cuenta_id"
                + " ORDER BY (k.en_curso_corte IS NULL), cu.Cuenta COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                filas.add(new Object[]{c.getLong(0), c.getString(1), c.isNull(2) ? null : c.getInt(2),
                        c.getLong(3), c.isNull(4) ? null : c.getInt(4)});
            }
        }

        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (20 * d), (int) (8 * d), (int) (20 * d), 0);
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(caja);

        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle("⚖ Conciliación de cuentas")
                .setView(scroll)
                .setNegativeButton("Cerrar", (dd, w) -> ultimaCuentaId = null)
                .create();
        dialogo.setOnCancelListener(dd -> ultimaCuentaId = null);

        TextView ayuda = new TextView(ctx);
        ayuda.setText(filas.isEmpty()
                ? "Aún no hay cuentas en conciliación. Agrega la primera con ＋."
                : "Toca una cuenta para conciliarla. Mantén presionada para quitarla de la lista.");
        ayuda.setTextColor(Color.parseColor("#1F3FA6"));
        ayuda.setPadding(0, 0, 0, (int) (6 * d));
        caja.addView(ayuda);

        // ⭐ (4-dic, Jorge) filtro arriba: buscar la cuenta sin recorrer la lista
        if (!filas.isEmpty()) caja.addView(A43_FiltroLista.crear(ctx, caja, "Filtrar cuentas"));

        // ⭐ (2-dic, Jorge) ＋ al inicio de la lista, como en vencimientos.
        TextView agregar = opcion(ctx, "＋ Agregar cuenta");
        agregar.setOnClickListener(x -> {
            dialogo.dismiss();
            agregarCuenta(ctx, acciones);
        });
        caja.addView(agregar);

        for (Object[] f : filas) {
            final long id = (Long) f[0];
            final String nombre = (String) f[1];
            String estado = estadoParaLista(db, id, nombre);
            TextView b = opcion(ctx, nombre + "\n" + estado);
            A43_FiltroLista.fila(b, nombre + " " + estado);
            if (ultimaCuentaId != null && ultimaCuentaId == id) {
                android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{Color.parseColor("#FFE082"), Color.parseColor("#C5E1A5"), Color.parseColor("#9CCC65")});
                g.setCornerRadius(10 * d);
                g.setStroke((int) (2 * d), Color.parseColor("#F9A825"));
                b.setBackground(g);
            }
            b.setOnClickListener(x -> {
                dialogo.dismiss();
                conciliar(ctx, id, nombre, acciones);
            });
            b.setOnLongClickListener(x -> {
                new AlertDialog.Builder(ctx)
                        .setTitle("Quitar de la lista")
                        .setMessage("¿Quitar \"" + nombre + "\" de la conciliación? Se borran su último cuadre"
                                + " y sus ✓. La cuenta y sus registros no cambian.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Quitar", (dd, w) -> {
                            SQLiteDatabase db2 = abrir(ctx);
                            db2.delete(M, "cuenta_id = ?", new String[]{String.valueOf(id)});
                            db2.delete(T, "cuenta_id = ?", new String[]{String.valueOf(id)});
                            dialogo.dismiss();
                            mostrar(ctx, acciones);
                        })
                        .show();
                return true;
            });
            caja.addView(b);
        }
        dialogo.show();
    }

    /**
     * ⭐ (29-nov, Jorge) Estado de la cuenta en la lista, en dos partes:
     *  - el último cuadre: "✓ Conciliada al …" o "⚠ Modificada después de conciliar al …"
     *    (los libros a esa fecha ya no suman lo conciliado), o "Sin conciliar";
     *  - la conciliación en curso, si se escribió el saldo del banco: "cuadra (falta confirmar)"
     *    o "no cuadra: diferencia $ …", a su fecha de corte.
     */
    /** "\n  hecha el 30/11/2026 00:22" a partir de fecha_registro (yyyy-MM-dd HH:mm:ss). */
    private static String fechaHoraRegistro(SQLiteDatabase db, long id) {
        try (Cursor c = db.rawQuery("SELECT fecha_registro FROM " + T + " WHERE cuenta_id = ?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst() || c.isNull(0)) return "";
            String r = c.getString(0); // 2026-11-30 00:22:04
            if (r.length() < 16) return "";
            return "\n   hecha el " + r.substring(8, 10) + "/" + r.substring(5, 7) + "/" + r.substring(0, 4)
                    + " " + r.substring(11, 16);
        }
    }

    private static String estadoParaLista(SQLiteDatabase db, long id, String nombre) {
        Estado e = leerEstado(db, id, nombre);
        String cuadre;
        if (e.fechaUltima == null) {
            cuadre = "Sin conciliar";
        } else {
            long hoyLibros = libros(db, id, e.fechaUltima);
            if (hoyLibros != e.librosUltimo) {
                cuadre = "⚠ Modificada después de conciliar al " + fecha(e.fechaUltima)
                        + ": libros $ " + hoyLibros + " (eran $ " + e.librosUltimo + ")";
            } else {
                // ⭐ (30-nov, Jorge) Valores del cuadre al frente de la fecha.
                cuadre = "✓ Conciliada al " + fecha(e.fechaUltima)
                        + " · Libros $ " + e.librosUltimo + " · Banco $ " + e.bancoUltimo
                        + " · Dif. $ " + e.diferenciaAceptada
                        + fechaHoraRegistro(db, id);
            }
        }
        if (!bancoEscrito(e.bancoPesos)) return cuadre;
        long banco = e.signo * aMiles(e.bancoPesos);
        long dif = libros(db, id, e.corte) - banco;
        String curso = Math.abs(dif) <= TOLERANCIA
                ? "⏳ Al " + fecha(e.corte) + " cuadra (falta confirmar)"
                : "⏳ Al " + fecha(e.corte) + " no cuadra: diferencia $ " + dif;
        return cuadre + "\n" + curso;
    }

    /**
     * ⭐ (8-dic, Jorge) Resumen para el indicador ⚖ (A46) en F1 e Informes:
     * {cuentas en la lista, en curso (⏳ con saldo del banco escrito), modificadas después de
     * conciliar (⚠), sin conciliar nunca}. Mismo criterio que estadoParaLista.
     */
    public static int[] resumenParaIndicador(Context ctx) {
        SQLiteDatabase db = abrir(ctx);
        int total = 0, enCurso = 0, modificadas = 0, nunca = 0;
        try (Cursor c = db.rawQuery("SELECT k.cuenta_id, cu.Cuenta FROM " + T + " k"
                + " JOIN cuentas cu ON cu.cuenta_id = k.cuenta_id", null)) {
            while (c.moveToNext()) {
                total++;
                Estado e = leerEstado(db, c.getLong(0), c.getString(1));
                if (bancoEscrito(e.bancoPesos)) enCurso++;
                if (e.fechaUltima == null) nunca++;
                else if (libros(db, e.cuentaId, e.fechaUltima) != e.librosUltimo) modificadas++;
            }
        }
        return new int[]{total, enCurso, modificadas, nunca};
    }

    private static void agregarCuenta(Context ctx, Acciones acciones) {
        SQLiteDatabase db = abrir(ctx);
        final List<Long> ids = new ArrayList<>();
        final List<String> nombres = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT cuenta_id, Cuenta FROM cuentas WHERE cuenta_id NOT IN (SELECT cuenta_id FROM "
                + T + ") ORDER BY Cuenta COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
                nombres.add(c.getString(1));
            }
        }
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), 0);
        EditText filtro = new EditText(ctx);
        filtro.setHint("Escribe para filtrar");
        filtro.setSingleLine(true);
        caja.addView(filtro);
        final List<Integer> visibles = new ArrayList<>();
        ArrayAdapter<String> adaptador = new ArrayAdapter<>(ctx, android.R.layout.simple_list_item_1, new ArrayList<>());
        ListView lista = new ListView(ctx);
        lista.setAdapter(adaptador);
        caja.addView(lista, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.5)));
        Runnable filtrar = () -> {
            String q = filtro.getText().toString().trim().toLowerCase(Locale.ROOT);
            visibles.clear();
            adaptador.clear();
            for (int i = 0; i < nombres.size(); i++) {
                if (q.isEmpty() || nombres.get(i).toLowerCase(Locale.ROOT).contains(q)) {
                    visibles.add(i);
                    adaptador.add(nombres.get(i));
                }
            }
            adaptador.notifyDataSetChanged();
        };
        filtro.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { filtrar.run(); }
        });
        filtrar.run();
        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle("＋ Cuenta a conciliar")
                .setView(caja)
                .setNegativeButton("Volver", (dd, w) -> mostrar(ctx, acciones))
                .create();
        lista.setOnItemClickListener((p, v, pos, idx) -> {
            int i = visibles.get(pos);
            SQLiteDatabase db2 = abrir(ctx);
            asegurarFila(db2, ids.get(i));
            dialogo.dismiss();
            conciliar(ctx, ids.get(i), nombres.get(i), acciones);
        });
        dialogo.show();
    }

    // ─────────────────────────────────────────────
    //  Pantalla 2: conciliar una cuenta
    // ─────────────────────────────────────────────

    public static void conciliar(Context ctx, long cuentaId, String cuenta, Acciones accionesDadas) {
        final Acciones acciones = accionesDadas != null ? accionesDadas : accionesPorDefecto(ctx);
        // Volvimos a la conciliación: ya no hace falta el botón de regreso en F1.
        volverCuentaId = null;
        volverCuenta = null;
        if (ctx instanceof android.app.Activity) ocultarBotonVolver((android.app.Activity) ctx);
        final SQLiteDatabase db = abrir(ctx);
        final Estado e = leerEstado(db, cuentaId, cuenta);
        float d = ctx.getResources().getDisplayMetrics().density;

        LinearLayout raiz = new LinearLayout(ctx);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding((int) (12 * d), (int) (4 * d), (int) (12 * d), 0);

        TextView ultima = texto(ctx, 13, "#424242");
        raiz.addView(ultima);

        LinearLayout filaCorte = new LinearLayout(ctx);
        Button corteBt = boton(ctx, "");
        filaCorte.addView(corteBt);
        raiz.addView(filaCorte);

        LinearLayout filaBanco = new LinearLayout(ctx);
        filaBanco.setGravity(Gravity.CENTER_VERTICAL);
        EditText banco = new EditText(ctx);
        banco.setHint("Saldo del banco en pesos");
        banco.setInputType(InputType.TYPE_CLASS_NUMBER);
        banco.setSingleLine(true);
        if (e.bancoPesos != null) banco.setText(String.valueOf(e.bancoPesos));
        filaBanco.addView(banco, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button signoBt = boton(ctx, "");
        LinearLayout.LayoutParams ps = new LinearLayout.LayoutParams((int) (64 * d), (int) (36 * d));
        ps.setMargins((int) (4 * d), 0, 0, 0);
        signoBt.setLayoutParams(ps);
        filaBanco.addView(signoBt);
        // ⭐ (2-dic, Jorge) El estado ("Escribe el saldo del banco.", "⚠ Diferencia…") va arriba
        // del campo del banco.
        TextView estadoTv = texto(ctx, 15, "#000000");
        estadoTv.setTypeface(Typeface.DEFAULT_BOLD);
        raiz.addView(estadoTv);
        raiz.addView(filaBanco);

        TextView resumen = texto(ctx, 15, "#000000");
        resumen.setTypeface(Typeface.DEFAULT_BOLD);
        raiz.addView(resumen);
        TextView marcasTv = texto(ctx, 13, "#1F3FA6");
        raiz.addView(marcasTv);
        TextView pistasTv = texto(ctx, 13, "#6A1B9A"); // ⭐ fase 3
        pistasTv.setTypeface(Typeface.DEFAULT_BOLD);
        raiz.addView(pistasTv);

        // ⭐ (2-dic, Jorge) Anchos de columna medidos con la letra real del equipo: con anchos
        // fijos en dp, en el Pad (letra más grande) "Fecha" y el documento se partían en dos.
        TextView muestra = celda(ctx, d, 0, Gravity.START);
        muestra.setTypeface(Typeface.DEFAULT_BOLD);
        android.text.TextPaint tp = muestra.getPaint();
        int relleno = (int) (10 * d);
        final int wFecha = (int) Math.ceil(Math.max(tp.measureText("00/00"), tp.measureText("Fecha"))) + relleno;
        final int wDoc = (int) Math.ceil(Math.max(tp.measureText("00000"), tp.measureText("Doc"))) + relleno;
        final int wValor = (int) Math.ceil(Math.max(tp.measureText("$ -00000"), tp.measureText("Valor"))) + relleno;
        final int wCb = (int) (40 * d);

        final List<Linea> datos = new ArrayList<>();
        final AlertDialog[] dialogoAbierto = new AlertDialog[1];
        final boolean[] saliendoAF1 = {false};   // ir a F1: no cerrar ni ir a la lista
        final boolean[] irALista = {false};      // ◀ Cuentas
        final boolean[] listoParaCerrar = {false}; // cuadra y hay saldo del banco
        final Runnable[] recalcular = new Runnable[1];
        BaseAdapter adaptador = new BaseAdapter() {
            @Override public int getCount() { return datos.size(); }
            @Override public Object getItem(int i) { return datos.get(i); }
            @Override public long getItemId(int i) { return i; }
            // ⭐ (2-dic, Jorge) Formato de tabla como la lista de transacciones (F3): una fila por
            // línea con Fecha · Doc · Valor (rojo/verde) · ✓ · Descripción, letra grande y
            // separadores cian. Solo cambia lo visual; tocar la fila abre el documento en F1.
            @Override public View getView(int i, View v, ViewGroup p) {
                LinearLayout caja;
                if (v == null) {
                    caja = new LinearLayout(ctx);
                    caja.setOrientation(LinearLayout.VERTICAL);
                    TextView pista = new TextView(ctx);
                    pista.setTextSize(13);
                    pista.setTypeface(Typeface.DEFAULT_BOLD);
                    pista.setTextColor(Color.parseColor("#6A1B9A"));
                    pista.setPadding((int) (6 * d), (int) (3 * d), (int) (6 * d), 0);
                    caja.addView(pista);
                    LinearLayout fila = new LinearLayout(ctx);
                    fila.setGravity(Gravity.CENTER_VERTICAL);
                    fila.setBaselineAligned(false);
                    fila.addView(celda(ctx, d, wFecha, Gravity.START));
                    fila.addView(celda(ctx, d, wDoc, Gravity.CENTER));
                    fila.addView(celda(ctx, d, wValor, Gravity.END));
                    CheckBox cb = new CheckBox(ctx);
                    cb.setLayoutParams(new LinearLayout.LayoutParams(wCb,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    fila.addView(cb);
                    TextView desc = celda(ctx, d, 0, Gravity.START);
                    desc.setMaxLines(2);
                    desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    fila.addView(desc);
                    caja.addView(fila);
                } else {
                    caja = (LinearLayout) v;
                }
                TextView pista = (TextView) caja.getChildAt(0);
                LinearLayout fila = (LinearLayout) caja.getChildAt(1);
                TextView fe = (TextView) fila.getChildAt(0);
                TextView doc = (TextView) fila.getChildAt(1);
                TextView val = (TextView) fila.getChildAt(2);
                CheckBox cb = (CheckBox) fila.getChildAt(3);
                TextView desc = (TextView) fila.getChildAt(4);

                final Linea li = datos.get(i);
                android.graphics.drawable.GradientDrawable fondo = new android.graphics.drawable.GradientDrawable();
                fondo.setColor(li.pista != null ? Color.parseColor("#FFF59D") : Color.WHITE);
                fondo.setStroke((int) (1.5f * d), Color.parseColor("#80DEEA"));
                caja.setBackground(fondo);
                pista.setVisibility(li.pista != null ? View.VISIBLE : View.GONE);
                pista.setText(li.pista != null ? "🔎 " + li.pista : "");

                fe.setText(fechaFila(li.fecha, li.fecha)); // dd/mm
                doc.setText(li.documento);
                val.setText("$ " + li.valor);
                val.setTextColor(Color.parseColor(li.valor < 0 ? "#D32F2F" : "#2E7D32"));
                desc.setText(li.descripcion);
                cb.setOnCheckedChangeListener(null);
                cb.setChecked(li.marcada);
                cb.setOnCheckedChangeListener((b, si) -> {
                    li.marcada = si;
                    marcar(db, e.cuentaId, li, si);
                    recalcular[0].run();
                });
                View.OnClickListener abrir = x -> {
                    if ("0".equals(li.documento.trim())) {
                        A1BASES.A47_Aviso.makeText(ctx, "Saldo inicial (doc 0): no se modifica desde aquí.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    marcarSalida(e);
                    saliendoAF1[0] = true;
                    dialogoAbierto[0].dismiss();
                    acciones.abrirDocumento(li.documento);
                };
                for (View c : new View[]{fe, doc, val, desc, pista}) c.setOnClickListener(abrir);
                return caja;
            }
        };
        // ⭐ (2-dic, Jorge) Ventana: desde el último cuadre / último mes.
        LinearLayout filaVentana = new LinearLayout(ctx);
        filaVentana.setBaselineAligned(false);
        Button ventCuadreBt = boton(ctx, "");
        Button ventMesBt = boton(ctx, "Último mes");
        ventCuadreBt.setTextSize(13);
        ventMesBt.setTextSize(13);
        filaVentana.addView(ventCuadreBt);
        filaVentana.addView(ventMesBt);
        raiz.addView(filaVentana);

        LinearLayout encabezado = new LinearLayout(ctx);
        encabezado.setBaselineAligned(false);
        String[] titulos = {"Fecha", "Doc", "Valor", "✓", "Descripción"};
        int[] anchos = {wFecha, wDoc, wValor, wCb, 0};
        int[] grav = {Gravity.START, Gravity.CENTER, Gravity.END, Gravity.CENTER, Gravity.START};
        for (int k = 0; k < titulos.length; k++) {
            TextView h = celda(ctx, d, anchos[k], grav[k]);
            h.setText(titulos[k]);
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setTextColor(Color.parseColor("#E09B1A"));
            encabezado.addView(h);
        }
        raiz.addView(encabezado);

        ListView lista = new ListView(ctx);
        lista.setDivider(null);
        lista.setAdapter(adaptador);
        // ⭐ (2-dic, Jorge) Alto según las filas, con tope: con alto fijo del 40 % la tabla
        // empujaba fuera de la pantalla los botones finales en el celular (13T).
        boolean tableta = ctx.getResources().getConfiguration().smallestScreenWidthDp >= 600;
        final int altoMax = (int) (ctx.getResources().getDisplayMetrics().heightPixels * (tableta ? 0.40 : 0.26));
        raiz.addView(lista, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, altoMax));

        LinearLayout acciones1 = new LinearLayout(ctx);
        Button registrar = boton(ctx, "＋ Nuevo documento");
        Button conciliada = boton(ctx, "✔ Conciliada");
        // ⭐ (15-dic, Jorge) Agregar líneas a un documento ya existente de cualquier fecha.
        Button aExistente = boton(ctx, "📝 Editar documento según fecha");
        // ⭐ (15-dic) textos más largos: alto según el texto (hasta dos líneas en el 13T).
        for (Button bt : new Button[]{registrar, aExistente}) {
            bt.setTextSize(13);
            bt.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
            bt.setMinHeight((int) (36 * ctx.getResources().getDisplayMetrics().density));
        }
        acciones1.addView(registrar);
        acciones1.addView(aExistente);
        acciones1.addView(conciliada);
        raiz.addView(acciones1);
        LinearLayout acciones2 = new LinearLayout(ctx);
        // ⭐ (30-nov) Sin esto LinearLayout alinea los botones por la línea base del texto, y el de
        // dos renglones queda más abajo que "◀ Cuentas".
        acciones2.setBaselineAligned(false);
        // ⭐ (29-nov, Jorge) Si cuadra se concilia sola; el único botón es la decisión de dejarla
        // descuadrada por causas externas. "✔ Conciliada" ya no se muestra.
        Button conDiferencia = boton(ctx, "¿Queda descuadrada por causas externas?");
        Button verLineasBt = boton(ctx, "☰ Ver líneas");
        Button volver = boton(ctx, "◀ Lista cuentas");
        conDiferencia.setTextSize(13);
        conDiferencia.setMaxLines(2);
        acciones2.addView(conDiferencia);
        acciones2.addView(verLineasBt);
        // ⭐ (27-dic, Jorge) cotejar con el auxiliar sin salir de la conciliación
        Button auxiliarBt = boton(ctx, "📒 Auxiliar");
        acciones2.addView(auxiliarBt);
        acciones2.addView(volver);
        raiz.addView(acciones2);

        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle("⚖ " + cuenta)
                .setView(raiz)
                .setNegativeButton("Cerrar", null)
                .create();
        dialogoAbierto[0] = dialogo;

        // ⭐ (29-nov, Jorge) Si cuadra, la pantalla queda compacta: la lista, los ✓ y ＋ Registrar
        // solo se ven si se pide con ☰ Ver líneas. Con diferencia se ve todo.
        final boolean[] verLineas = {false};
        final long[] calc = new long[3]; // banco con signo (miles), libros, diferencia
        // ⭐ (29-nov, Jorge) Conciliación automática: si cuadra (diferencia 0 o ±1 de redondeo) y el
        // dato se queda quieto 1,5 s (para no cerrar con cifras a medio escribir), se cierra sola.
        final Runnable[] auto = new Runnable[1];
        auto[0] = () -> {
            if (e.cerrada) return;
            long dif = calc[1] - calc[0];
            try {
                e.cerrada = true;
                cerrarVerificado(db, e, calc[0], calc[1]);
                // ⭐ (29-nov, Jorge) Terminado el paso, se va a la lista de cuentas con su estado.
                ultimaCuentaId = e.cuentaId;
                if (dialogo.isShowing()) dialogo.dismiss();
                A1BASES.A47_Aviso.makeText(ctx, "✓ " + e.cuenta + ": conciliada al " + fecha(e.corte)
                        + (dif != 0 ? " (redondeo $ " + dif + ")" : ""), Toast.LENGTH_LONG).show();
                mostrar(ctx, acciones);
            } catch (Exception ex) {
                e.cerrada = false;
                android.util.Log.e("A41_Conciliacion", "No se pudo conciliar automáticamente", ex);
                new AlertDialog.Builder(ctx)
                        .setTitle("✗ La conciliación NO quedó guardada")
                        .setMessage(e.cuenta + "\n\nDetalle: " + ex.getMessage())
                        .setPositiveButton("Entendido", null)
                        .show();
            }
        };
        // Temporizador de los 2 s: solo actúa si la ventana sigue abierta (si se fue a F1, no).
        final Runnable[] espera = new Runnable[1];
        espera[0] = () -> {
            if (dialogo.isShowing() && !saliendoAF1[0]) auto[0].run();
        };
        recalcular[0] = () -> {
            long lib = libros(db, e.cuentaId, e.corte);
            // ⭐ (30-nov, bug de Jorge) Menos de 500 pesos redondea a 0 mil: con libros en 0 el primer
            // dígito ya "cuadraba" y sacaba al usuario. Se toma como saldo aún sin escribir, salvo
            // un "0" exacto (banco en cero de verdad).
            Long bancoMiles = !bancoEscrito(e.bancoPesos) ? null : e.signo * aMiles(e.bancoPesos);
            if (e.fechaUltima == null) {
                ultima.setText("Nunca conciliada.");
            } else {
                long libAntes = libros(db, e.cuentaId, e.fechaUltima);
                String txt = "Último cuadre: " + fecha(e.fechaUltima) + " · libros $ " + e.librosUltimo
                        + (e.diferenciaAceptada != 0 ? " · dif. aceptada $ " + e.diferenciaAceptada : "");
                if (libAntes != e.librosUltimo) {
                    txt += "\n⚠ Los libros a esa fecha cambiaron: hoy suman $ " + libAntes
                            + ". Se modificó algo ya conciliado.";
                }
                ultima.setText(txt);
            }
            corteBt.setText("📅 Corte: " + fecha(e.corte));
            signoBt.setText(e.signo < 0 ? "−" : "+");
            int despues = lineasDespuesDelCorte(db, e.cuentaId, e.corte);
            resumen.setText("Libros $ " + lib + "   ·   Banco " + (bancoMiles == null ? "—" : "$ " + bancoMiles)
                    + (despues > 0 ? "\n(" + despues + " línea(s) después del corte no cuentan)" : ""));
            boolean corteValido = e.fechaUltima == null || e.corte >= e.fechaUltima;
            if (!corteValido) {
                estadoTv.setText("⚠ El corte es anterior al último cuadre (" + fecha(e.fechaUltima) + ").");
                estadoTv.setTextColor(Color.parseColor("#C62828"));
            } else if (bancoMiles == null) {
                estadoTv.setText("Escribe el saldo del banco.");
                estadoTv.setTextColor(Color.parseColor("#757575"));
            } else {
                long dif = lib - bancoMiles;
                if (dif == 0) {
                    estadoTv.setText("✓ Cuadra · se guarda en 2 s (sigue escribiendo si falta)");
                    estadoTv.setTextColor(Color.parseColor("#2E7D32"));
                } else if (Math.abs(dif) <= TOLERANCIA) {
                    estadoTv.setText("≈ Cuadra (redondeo $ " + dif + ") · se guarda en 2 s (sigue escribiendo si falta)");
                    estadoTv.setTextColor(Color.parseColor("#2E7D32"));
                } else {
                    estadoTv.setText("⚠ Diferencia $ " + dif + "  (libros − banco)");
                    estadoTv.setTextColor(Color.parseColor("#C62828"));
                }
                calc[0] = bancoMiles;
                calc[2] = dif;
            }
            calc[1] = lib;
            int n = 0;
            long conMarca = 0, sinMarca = 0;
            for (Linea li : datos) {
                if (li.marcada) {
                    n++;
                    conMarca += li.valor;
                } else {
                    sinMarca += li.valor;
                }
            }
            marcasTv.setText("✓ " + n + "/" + datos.size() + " · $ " + conMarca + "   ·   Sin ✓ $ " + sinMarca);
            boolean listo = corteValido && bancoMiles != null;
            conciliada.setVisibility(View.GONE);
            boolean cuadra = listo && Math.abs(lib - bancoMiles) <= TOLERANCIA;
            listoParaCerrar[0] = cuadra;
            // ⭐ (30-nov, Jorge) Al cuadrar mientras se escribe NO se cierra de inmediato: una cifra a
            // medio escribir puede coincidir con los libros (p. ej. libros 1 y "1000" de 1.000.000).
            // Se guarda tras 2 s sin escribir (cada tecla reinicia la espera) o al tocar ✓ del teclado.
            raiz.removeCallbacks(espera[0]);
            if (cuadra && !e.cerrada && dialogo.isShowing()) raiz.postDelayed(espera[0], 2000);
            // (5) "¿Queda descuadrada…?" en dos renglones: la fila 2 sube de altura y se alinea
            int alto = (int) ((listo && !cuadra ? 56 : 36) * d);
            for (Button bt : new Button[]{conDiferencia, verLineasBt, volver}) {
                bt.getLayoutParams().height = alto;
                bt.requestLayout();
            }
            // ⭐ fase 3: pistas para hallar la diferencia
            boolean cambio = false;
            int nPistas = 0, primera = -1;
            long difActual = listo ? lib - bancoMiles : 0;
            for (int k = 0; k < datos.size(); k++) {
                Linea li = datos.get(k);
                String nueva = listo && !cuadra && !li.marcada ? pistaPara(li.valor, difActual) : null;
                if (nueva != null) {
                    nPistas++;
                    if (primera < 0) primera = k;
                }
                if (nueva == null ? li.pista != null : !nueva.equals(li.pista)) {
                    li.pista = nueva;
                    cambio = true;
                }
            }
            if (listo && !cuadra) {
                String t = nPistas > 0
                        ? "🔎 " + nPistas + " línea(s) sospechosa(s) resaltada(s) en amarillo."
                        : "🔎 Ninguna línea sin ✓ explica la diferencia: puede faltar un registro (＋ Nuevo documento"
                          + " o 📝 Editar documento según fecha) o ser varias líneas.";
                if (Math.abs(difActual) % 9 == 0 && nPistas == 0) {
                    t += "\n   La diferencia es divisible por 9: revisa cifras intercambiadas al digitar.";
                }
                pistasTv.setText(t);
                pistasTv.setVisibility(View.VISIBLE);
            } else {
                pistasTv.setVisibility(View.GONE);
            }
            if (cambio) {
                final int ir = primera;
                lista.post(() -> {
                    adaptador.notifyDataSetChanged();
                    if (ir >= 0) lista.setSelection(ir);
                });
            }
            boolean todo = !cuadra || verLineas[0];
            int vis = todo ? View.VISIBLE : View.GONE;
            lista.setVisibility(vis);
            encabezado.setVisibility(vis);
            filaVentana.setVisibility(vis);
            marcasTv.setVisibility(vis);
            // ⭐ (2-dic) Ventana elegida resaltada; sin cuadre previo solo existe "Último mes".
            boolean hayCuadre = e.fechaUltima != null;
            ventCuadreBt.setVisibility(hayCuadre ? View.VISIBLE : View.GONE);
            if (hayCuadre) ventCuadreBt.setText("Desde último cuadre " + fechaFila(e.fechaUltima, 0));
            boolean enCuadre = hayCuadre && ventana == 0;
            ventCuadreBt.setTypeface(enCuadre ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            ventMesBt.setTypeface(enCuadre ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
            ventCuadreBt.setAlpha(enCuadre ? 1f : 0.55f);
            ventMesBt.setAlpha(enCuadre ? 0.55f : 1f);
            registrar.setVisibility(vis);
            aExistente.setVisibility(vis);
            conDiferencia.setVisibility(listo && !cuadra ? View.VISIBLE : View.GONE);
            verLineasBt.setVisibility(cuadra ? View.VISIBLE : View.GONE);
            verLineasBt.setText(verLineas[0] ? "☰ Ocultar líneas" : "☰ Ver líneas");
            if (todo) lista.post(() -> ajustarAltoLista(lista, adaptador, altoMax));
        };
        Runnable recargar = () -> {
            datos.clear();
            datos.addAll(lineas(db, e));
            adaptador.notifyDataSetChanged();
            recalcular[0].run();
        };

        corteBt.setOnClickListener(x -> {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(e.corte / 10000, (e.corte / 100) % 100 - 1, e.corte % 100);
            new android.app.DatePickerDialog(ctx, (vw, a, m, dia) -> {
                e.corte = a * 10000 + (m + 1) * 100 + dia;
                guardarEnCurso(db, e);
                recargar.run();
            }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
                    cal.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });
        signoBt.setOnClickListener(x -> {
            e.signo = -e.signo;
            guardarEnCurso(db, e);
            recalcular[0].run();
        });
        banco.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                String t = s.toString().replaceAll("[^0-9]", "");
                try {
                    e.bancoPesos = t.isEmpty() ? null : Long.parseLong(t);
                } catch (NumberFormatException ex) {
                    e.bancoPesos = null;
                }
                guardarEnCurso(db, e);
                recalcular[0].run();
            }
        });
        ventCuadreBt.setOnClickListener(x -> {
            ventana = 0;
            recargar.run();
        });
        ventMesBt.setOnClickListener(x -> {
            ventana = 1;
            recargar.run();
        });
        verLineasBt.setOnClickListener(x -> {
            verLineas[0] = !verLineas[0];
            recalcular[0].run();
        });
        auxiliarBt.setOnClickListener(x -> auxiliar(ctx, cuentaId, cuenta, cuentaId, e.corte));
        volver.setOnClickListener(x -> {
            irALista[0] = true;
            dialogo.dismiss();
        });
        aExistente.setOnClickListener(x -> {
            int c0 = e.corte;
            new android.app.DatePickerDialog(ctx, (dp, a, m, dd) -> {
                int fecha = a * 10000 + (m + 1) * 100 + dd;
                List<String[]> docs;
                try {
                    docs = A1BASES.A45_RegistroVencimientos.documentosDeFecha(ctx, fecha);
                } catch (Exception ex) {
                    docs = new ArrayList<>();
                }
                if (docs.isEmpty()) {
                    A1BASES.A47_Aviso.makeText(ctx, "No hay documentos el " + fecha(fecha) + ".", Toast.LENGTH_LONG).show();
                    return;
                }
                final List<String[]> lista2 = docs;
                String[] items = new String[docs.size()];
                for (int k = 0; k < docs.size(); k++) {
                    String[] r = docs.get(k);
                    items[k] = "Doc " + r[0] + " · " + r[1] + (Integer.parseInt(r[1]) == 1 ? " línea" : " líneas")
                            + (r[2] == null || r[2].isEmpty() ? "" : " · " + r[2]);
                }
                new AlertDialog.Builder(ctx)
                        .setTitle("📝 Documentos del " + fecha(fecha))
                        .setItems(items, (d2, w) -> {
                            guardarEnCurso(db, e);
                            marcarSalida(e);
                            saliendoAF1[0] = true;
                            dialogo.dismiss();
                            abrirEnEdicion(ctx, lista2.get(w)[0]);
                            A1BASES.A47_Aviso.makeText(ctx, "Agrega las líneas en Edición. Al guardar vuelves a la conciliación (o con ⚖ Volver).",
                                    Toast.LENGTH_LONG).show();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            }, c0 / 10000, (c0 / 100) % 100 - 1, c0 % 100).show();
        });
        registrar.setOnClickListener(x -> {
            guardarEnCurso(db, e);
            marcarSalida(e);
            saliendoAF1[0] = true;
            dialogo.dismiss();
            acciones.nuevoDocumento();
            A1BASES.A47_Aviso.makeText(ctx, "Al guardar el documento vuelves a la conciliación (o con ⚖ Volver).",
                    Toast.LENGTH_LONG).show();
        });
        // ⭐ (30-nov, Jorge) Si cuadra se guarda sola: con ✓ del teclado, o al salir de la ventana
        // (◀ Cuentas, Cerrar, atrás). Ir a F1 no la cierra. Al salir, esta cuenta queda resaltada.
        banco.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        banco.setOnEditorActionListener((v, accion, ev) -> {
            if (listoParaCerrar[0]) {
                auto[0].run();
                return true;
            }
            return false;
        });
        dialogo.setOnDismissListener(di -> {
            ultimaCuentaId = e.cuentaId;
            if (saliendoAF1[0] || e.cerrada) return;
            if (listoParaCerrar[0]) {
                auto[0].run(); // guarda y muestra la lista
            } else if (irALista[0]) {
                mostrar(ctx, acciones);
            }
        });
        conciliada.setOnClickListener(x -> confirmarCierre(ctx, db, e, calc, false, dialogo, acciones));
        conDiferencia.setOnClickListener(x -> confirmarCierre(ctx, db, e, calc, true, dialogo, acciones));

        // ⭐ Si se abre una cuenta por primera vez, la fila nace al escribir algo (guardarEnCurso).
        recargar.run();
        // (1) Si al abrir (p. ej. al volver de F1) ya cuadra, se guarda sin mostrar la ventana.
        if (listoParaCerrar[0]) {
            auto[0].run();
            return;
        }
        if (avisoAlAbrir != null) {
            estadoTv.setText(avisoAlAbrir);
            estadoTv.setTextColor(Color.parseColor("#2E7D32"));
            avisoAlAbrir = null;
        }
        dialogo.show();
        // ⭐ (2-dic, Jorge) Casi todo el ancho de la pantalla: en el celular (13T) la tabla se lee.
        if (dialogo.getWindow() != null) {
            dialogo.getWindow().setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.96),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static void confirmarCierre(Context ctx, SQLiteDatabase db, Estado e, long[] calc, boolean conDiferencia,
                                        AlertDialog dialogo, Acciones acciones) {
        long banco = calc[0], libros = calc[1], dif = calc[2];
        String msg = "Corte " + fecha(e.corte) + "\nLibros $ " + libros + " · Banco $ " + banco
                + "\nDiferencia $ " + dif
                + "\n\nLa cuenta queda conciliada con esta diferencia aceptada por causas externas."
                + " Los ✓ se borran. Cuando quieras la vuelves a conciliar y la lista de cuentas"
                + " muestra su estado.";
        new AlertDialog.Builder(ctx)
                .setTitle("¿Queda descuadrada por causas externas?")
                .setMessage(msg)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Sí, queda así", (dd, w) -> {
                    try {
                        e.cerrada = true; // desde aquí nada vuelve a escribir "en curso"
                        cerrarVerificado(db, e, banco, libros);
                        // ⭐ (30-nov, bug de Jorge) Antes de armar la lista: el OnDismissListener corre
                        // después y la lista quedaba resaltando la cuenta anterior.
                        ultimaCuentaId = e.cuentaId;
                        dialogo.dismiss();
                        A1BASES.A47_Aviso.makeText(ctx, e.cuenta + ": conciliada al " + fecha(e.corte) + ".", Toast.LENGTH_LONG).show();
                        mostrar(ctx, acciones);
                    } catch (Exception ex) {
                        e.cerrada = false;
                        android.util.Log.e("A41_Conciliacion", "No se pudo cerrar la conciliación", ex);
                        new AlertDialog.Builder(ctx)
                                .setTitle("✗ La conciliación NO quedó guardada")
                                .setMessage(e.cuenta + "\n\nDetalle: " + ex.getMessage()
                                        + "\n\nVuelve a tocar Conciliada. Si se repite, envíale esta pantalla a Claude.")
                                .setPositiveButton("Entendido", null)
                                .show();
                    }
                })
                .show();
    }

    // ─────────────────────────────────────────────
    //  ⭐ (29-nov, Jorge, opción C) No perder el hilo al ir a F1:
    //   - al salir a F1 (abrir o registrar un documento) queda una marca de la cuenta;
    //   - B: al guardar o eliminar un documento en F1, la conciliación se reabre sola;
    //   - A: mientras tanto F1 muestra un botón fijo "⚖ Volver a conciliar" (respaldo si se
    //     cancela o se desvía). Mantenerlo presionado lo descarta.
    //  La marca es de la sesión (static): si la app se cierra, se pierde, y lo escrito en la
    //  conciliación sigue guardado en la BD (en curso).
    // ─────────────────────────────────────────────

    /** Mensaje para la próxima apertura de una cuenta (tras la conciliación automática). */
    private static String avisoAlAbrir;
    /** (30-nov, Jorge) Última cuenta de la que se salió: se resalta en la lista hasta cerrarla. */
    private static Long ultimaCuentaId;

    private static Long volverCuentaId;
    private static String volverCuenta;
    private static final String TAG_BOTON = "A41_volver_conciliar";

    private static void marcarSalida(Estado e) {
        volverCuentaId = e.cuentaId;
        volverCuenta = e.cuenta;
    }

    // ─────────────────────────────────────────────
    //  ⭐ (29-nov, Jorge, fase 2) Alarma: un documento cambió un saldo ya conciliado.
    //  Se toma una foto de los libros de cada cuenta conciliada a su fecha de cuadre justo antes
    //  de guardar o eliminar, y se compara después. Solo avisa si el saldo cambió de verdad
    //  (cambiar una descripción o un documento posterior al cuadre no avisa).
    // ─────────────────────────────────────────────

    /** Antes de guardar o eliminar: cuenta_id → {fecha del cuadre, libros a esa fecha}. */
    public static java.util.Map<Long, long[]> fotoSaldosConciliados(Context ctx) {
        java.util.Map<Long, long[]> foto = new java.util.HashMap<>();
        if (ctx == null) return foto;
        try {
            SQLiteDatabase db = abrir(ctx);
            List<long[]> filas = new ArrayList<>();
            try (Cursor c = db.rawQuery("SELECT cuenta_id, fecha_ultima FROM " + T
                    + " WHERE fecha_ultima IS NOT NULL", null)) {
                while (c.moveToNext()) filas.add(new long[]{c.getLong(0), c.getLong(1)});
            }
            for (long[] f : filas) {
                foto.put(f[0], new long[]{f[1], libros(db, f[0], (int) f[1])});
            }
        } catch (Exception ignored) { }
        return foto;
    }

    /**
     * Después de guardar o eliminar con éxito: avisa si cambió un saldo conciliado y, si se
     * vino de una conciliación, vuelve a ella (después del aviso, si lo hay).
     */
    public static void despuesDeGuardarEnF1(android.app.Activity act, java.util.Map<Long, long[]> antes) {
        if (act == null) return;
        StringBuilder msg = new StringBuilder();
        long primera = -1;
        String primeraNombre = null;
        try {
            SQLiteDatabase db = abrir(act);
            if (antes != null) {
                for (java.util.Map.Entry<Long, long[]> en : antes.entrySet()) {
                    long id = en.getKey();
                    int fecha = (int) en.getValue()[0];
                    long ahora = libros(db, id, fecha);
                    if (ahora == en.getValue()[1]) continue;
                    String nombre = nombreCuenta(db, id);
                    if (primera < 0) {
                        primera = id;
                        primeraNombre = nombre;
                    }
                    msg.append("\n• ").append(nombre).append(" (conciliada al ").append(fecha(fecha))
                            .append("): libros a esa fecha pasan de $ ").append(en.getValue()[1])
                            .append(" a $ ").append(ahora).append(".");
                }
            }
        } catch (Exception ignored) { }
        if (msg.length() == 0) {
            alTerminarDocumentoEnF1(act);
            return;
        }
        final long idIr = primera;
        final String nombreIr = primeraNombre;
        final boolean hayRegreso = volverCuentaId != null;
        AlertDialog.Builder b = new AlertDialog.Builder(act)
                .setTitle("⚠ Cambió un saldo ya conciliado")
                .setMessage("Este documento modificó un saldo que ya cuadraba:" + msg
                        + "\n\nSi fue un error, corrige el documento; si es correcto, vuelve a conciliar la cuenta.")
                .setCancelable(false)
                .setPositiveButton(hayRegreso ? "Volver a conciliar" : "Entendido",
                        (d, w) -> alTerminarDocumentoEnF1(act));
        if (!hayRegreso) {
            b.setNeutralButton("⚖ Ir a conciliar", (d, w) -> conciliar(act, idIr, nombreIr, null));
        }
        b.show();
    }

    private static String nombreCuenta(SQLiteDatabase db, long id) {
        try (Cursor c = db.rawQuery("SELECT Cuenta FROM cuentas WHERE cuenta_id = ?", new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? c.getString(0) : ("cuenta " + id);
        }
    }

    /** Si se vino de una conciliación, vuelve a ella. */
    public static void alTerminarDocumentoEnF1(android.app.Activity act) {
        if (act == null || volverCuentaId == null) return;
        final long id = volverCuentaId;
        final String nombre = volverCuenta;
        View raiz = act.findViewById(android.R.id.content);
        if (raiz == null) return;
        raiz.postDelayed(() -> {
            if (act.isFinishing() || volverCuentaId == null || volverCuentaId != id) return;
            conciliar(act, id, nombre, null);
        }, 700);
    }

    /** F1.onResume: muestra el botón de regreso si hay una conciliación pendiente. */
    public static void actualizarBotonVolver(android.app.Activity act) {
        if (act == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        View viejo = content.findViewWithTag(TAG_BOTON);
        if (volverCuentaId == null) {
            if (viejo != null) content.removeView(viejo);
            return;
        }
        if (viejo != null) content.removeView(viejo);
        float d = act.getResources().getDisplayMetrics().density;
        TextView b = new TextView(act);
        b.setTag(TAG_BOTON);
        // ⭐ (30-nov, Jorge) Arriba y con los datos de la conciliación, para no perder el foco en F1:
        // cuenta, libros, banco y diferencia al corte.
        String datos = "";
        try {
            SQLiteDatabase db = abrir(act);
            Estado e = leerEstado(db, volverCuentaId, volverCuenta);
            long lib = libros(db, volverCuentaId, e.corte);
            if (bancoEscrito(e.bancoPesos)) {
                long banco = e.signo * aMiles(e.bancoPesos);
                datos = "\nLibros $ " + lib + "\nBanco $ " + banco + "\nDif. $ " + (lib - banco);
            } else {
                datos = "\nLibros $ " + lib + "\nBanco —";
            }
            datos += "\nCorte " + fecha(e.corte);
        } catch (Exception ignored) { }
        b.setText("⚖ Volver a conciliar\n" + volverCuenta + datos);
        b.setMaxWidth((int) (act.getResources().getDisplayMetrics().widthPixels * 0.30));
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.BLACK);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        b.setElevation(8 * d);
        b.setPadding((int) (14 * d), (int) (10 * d), (int) (14 * d), (int) (10 * d));
        android.widget.FrameLayout.LayoutParams p = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        p.setMargins(0, (int) (56 * d), (int) (6 * d), 0);
        b.setLayoutParams(p);
        final long id = volverCuentaId;
        final String nombre = volverCuenta;
        b.setOnClickListener(x -> conciliar(act, id, nombre, null));
        b.setOnLongClickListener(x -> {
            new AlertDialog.Builder(act)
                    .setTitle("Dejar la conciliación")
                    .setMessage("¿Quitar el botón de regreso? Lo escrito en la conciliación de \""
                            + nombre + "\" sigue guardado; la retomas en Cuentas › ⚖.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Quitar", (dd, w) -> {
                        volverCuentaId = null;
                        volverCuenta = null;
                        ocultarBotonVolver(act);
                    })
                    .show();
            return true;
        });
        content.addView(b);
    }

    /** F1.onPause: el botón solo se ve sobre F1. */
    public static void ocultarBotonVolver(android.app.Activity act) {
        if (act == null) return;
        ViewGroup content = act.findViewById(android.R.id.content);
        if (content == null) return;
        View b = content.findViewWithTag(TAG_BOTON);
        if (b != null) content.removeView(b);
    }

    /** F1 visible en el NavHost (o null si no lo está, p. ej. Cuentas abierta desde el menú). */
    private static B_FRAGMENTS.F1_CrudDocumento f1Visible(androidx.fragment.app.FragmentActivity act) {
        try {
            androidx.fragment.app.Fragment host = act.getSupportFragmentManager()
                    .findFragmentById(com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf);
            if (!(host instanceof androidx.navigation.fragment.NavHostFragment)) return null;
            androidx.fragment.app.Fragment cur = host.getChildFragmentManager().getPrimaryNavigationFragment();
            if (cur instanceof B_FRAGMENTS.F1_CrudDocumento && cur.isAdded() && cur.getView() != null
                    && cur.getView().isShown()) {
                return (B_FRAGMENTS.F1_CrudDocumento) cur;
            }
        } catch (Exception ignored) { }
        return null;
    }

    /** Cierra Cuentas si está abierta como diálogo sobre F1. */
    private static void cerrarCuentasDialogo(B_FRAGMENTS.F1_CrudDocumento f1) {
        if (f1 == null) return;
        try {
            androidx.fragment.app.Fragment f2 = f1.getParentFragmentManager().findFragmentByTag("F21_CUENTAS");
            if (f2 instanceof androidx.fragment.app.DialogFragment) {
                ((androidx.fragment.app.DialogFragment) f2).dismiss();
            }
        } catch (Exception ignored) { }
    }

    /**
     * Ir a F1 desde A41, se abra desde F2 o desde F1.
     *  - Abrir documento: por el NavController con el mismo bundle que usa la consulta F3_2
     *    (Canal D: el documento entra a Edición).
     *  - Registrar: al área Crear (areaCreateNew_XGl). Si F1 está a la vista, se marca su radio
     *    Crear (como si lo tocara el usuario: respalda el área anterior); si no, se deja Crear
     *    como área a restaurar y se navega a F1.
     */
    static Acciones accionesPorDefecto(Context ctx) {
        return new Acciones() {
            @Override
            public void abrirDocumento(String documento) {
                if (!(ctx instanceof androidx.fragment.app.FragmentActivity)) return;
                androidx.fragment.app.FragmentActivity act = (androidx.fragment.app.FragmentActivity) ctx;
                try {
                    cerrarCuentasDialogo(f1Visible(act));
                    B_FRAGMENTS.F1_CrudDocumento.consultaAbiertaEnSesion = null;
                    android.os.Bundle bundle = new android.os.Bundle();
                    bundle.putString("keyDocumentNumber", documento);
                    bundle.putBoolean("fromVerItemTransaccion", true);
                    androidx.navigation.Navigation.findNavController(act, com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf)
                            .navigate(com.jj.appbalancev31.R.id.navf1, bundle);
                } catch (Exception ex) {
                    A1BASES.A47_Aviso.makeText(ctx, "No se pudo abrir el documento", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void nuevoDocumento() {
                if (!(ctx instanceof androidx.fragment.app.FragmentActivity)) return;
                androidx.fragment.app.FragmentActivity act = (androidx.fragment.app.FragmentActivity) ctx;
                try {
                    B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(act);
                    if (f1 != null) {
                        cerrarCuentasDialogo(f1);
                        if (f1.optionsDoc_XRg.getCheckedRadioButtonId() != com.jj.appbalancev31.R.id.create_XRb) {
                            f1.optionsDoc_XRg.check(com.jj.appbalancev31.R.id.create_XRb);
                        }
                        actualizarBotonVolver(act);
                        return;
                    }
                    act.getSharedPreferences("MyAppPreferences", Context.MODE_PRIVATE).edit()
                            .putInt("areaGuardadaCanalA", com.jj.appbalancev31.R.id.create_XRb)
                            .putInt("lastSelectedRadioButtonId", com.jj.appbalancev31.R.id.create_XRb)
                            .apply();
                    B_FRAGMENTS.F1_CrudDocumento.consultaAbiertaEnSesion = null;
                    androidx.navigation.Navigation.findNavController(act, com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf)
                            .navigate(com.jj.appbalancev31.R.id.navf1);
                } catch (Exception ex) {
                    A1BASES.A47_Aviso.makeText(ctx, "No se pudo abrir el área Crear", Toast.LENGTH_SHORT).show();
                }
            }
        };
    }

    // ─────────────────────────────────────────────
    //  ⭐ (27-dic, Jorge) 📒 Auxiliar: todos los movimientos de una cuenta con su saldo, en una
    //  ventana encima de la conciliación (al cerrarla se vuelve a la misma conciliación). Se puede
    //  consultar otra cuenta con el selector de arriba. En la cuenta que se concilia, las líneas
    //  posteriores al corte se ven en naranja: son las que no entran en "Libros".
    // ─────────────────────────────────────────────

    private static void auxiliar(Context ctx, long cuentaId, String cuenta, long cuentaConciliada, int corte) {
        SQLiteDatabase db = abrir(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        // fecha, documento, valor, saldo, descripción; ascendente para el saldo acumulado
        List<Object[]> filas = new ArrayList<>();
        long saldo = 0;
        try (Cursor c = db.rawQuery("SELECT " + FECHA + " AS f, IFNULL(t.c1_Documento, ''), IFNULL(t.c5_Valor, 0),"
                + " IFNULL(t.c6_Descripcion, '') FROM transacciones t WHERE t.cuenta_id = ?"
                + " ORDER BY f, CAST(t.c1_Documento AS INTEGER), CAST(t.c2_ItemDoc AS INTEGER)",
                new String[]{String.valueOf(cuentaId)})) {
            while (c.moveToNext()) {
                saldo += c.getLong(2);
                filas.add(new Object[]{c.getInt(0), c.getString(1), c.getLong(2), saldo, c.getString(3)});
            }
        }
        java.util.Collections.reverse(filas); // la más reciente arriba
        final boolean conCorte = cuentaId == cuentaConciliada;

        LinearLayout raiz = new LinearLayout(ctx);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding((int) (12 * d), (int) (4 * d), (int) (12 * d), 0);
        Button cuentaBt = boton(ctx, "📒 " + cuenta + "  ▾");
        cuentaBt.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (40 * d)));
        raiz.addView(cuentaBt);
        TextView resumen = texto(ctx, 16, "#1A237E");
        resumen.setTypeface(Typeface.DEFAULT_BOLD);
        String r = "Saldo $ " + saldo + "  ·  " + filas.size() + " movimiento(s)";
        if (conCorte) {
            int despues = lineasDespuesDelCorte(db, cuentaId, corte);
            if (despues > 0) r += "\nAl corte " + fecha(corte) + ": $ " + libros(db, cuentaId, corte)
                    + "  (" + despues + " línea(s) después, en naranja)";
        }
        resumen.setText(r);
        raiz.addView(resumen);

        final int wF = (int) (78 * d), wD = (int) (52 * d), wV = (int) (78 * d), wS = (int) (78 * d);
        LinearLayout enc = new LinearLayout(ctx);
        String[] titulos = {"Fecha", "Doc", "Valor", "Saldo", "Descripción"};
        int[] anchos = {wF, wD, wV, wS, 0};
        for (int i = 0; i < 5; i++) {
            TextView t = celda(ctx, d, anchos[i], i == 2 || i == 3 ? Gravity.END : Gravity.START);
            t.setText(titulos[i]);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(Color.parseColor("#E6A23C"));
            enc.addView(t);
        }
        raiz.addView(enc);

        ListView lista = new ListView(ctx);
        lista.setDividerHeight((int) d);
        lista.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return filas.size(); }
            @Override public Object getItem(int i) { return filas.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                LinearLayout fila = (LinearLayout) v;
                if (fila == null) {
                    fila = new LinearLayout(ctx);
                    for (int k = 0; k < 5; k++) fila.addView(celda(ctx, d, anchos[k], k == 2 || k == 3 ? Gravity.END : Gravity.START));
                    for (int k = 0; k < 5; k++) ((TextView) fila.getChildAt(k)).setTextSize(14);
                }
                Object[] o = filas.get(i);
                int f = (Integer) o[0];
                long val = (Long) o[2], sal = (Long) o[3];
                ((TextView) fila.getChildAt(0)).setText(fechaCorta(f));
                ((TextView) fila.getChildAt(1)).setText((String) o[1]);
                TextView vt = (TextView) fila.getChildAt(2);
                vt.setText("$ " + val);
                vt.setTextColor(Color.parseColor(val < 0 ? "#C62828" : "#2E7D32"));
                ((TextView) fila.getChildAt(3)).setText("$ " + sal);
                ((TextView) fila.getChildAt(4)).setText((String) o[4]);
                fila.setBackgroundColor(Color.parseColor(conCorte && f > corte ? "#FFE0B2" : "#FFFFFF"));
                return fila;
            }
        });
        int alto = (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.55);
        raiz.addView(lista, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, alto));
        if (filas.isEmpty()) {
            TextView vacio = texto(ctx, 15, "#555555");
            vacio.setText("Esta cuenta no tiene movimientos en el período abierto.");
            raiz.addView(vacio);
        }

        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("📒 Auxiliar")
                .setView(raiz)
                .setNegativeButton("Cerrar", null)
                .create();
        cuentaBt.setOnClickListener(x -> elegirCuenta(ctx, (id, nombre) -> {
            dlg.dismiss();
            auxiliar(ctx, id, nombre, cuentaConciliada, corte);
        }));
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout((int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.96),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    interface AlElegirCuenta { void elegida(long id, String nombre); }

    /** Lista A-Z de todas las cuentas con filtro (sin mayúsculas ni tildes, por palabras). */
    private static void elegirCuenta(Context ctx, AlElegirCuenta alElegir) {
        List<long[]> ids = new ArrayList<>();
        List<String> nombres = new ArrayList<>();
        try (Cursor c = abrir(ctx).rawQuery("SELECT cuenta_id, Cuenta FROM cuentas ORDER BY Cuenta COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                ids.add(new long[]{c.getLong(0)});
                nombres.add(c.getString(1));
            }
        }
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding((int) (16 * d), (int) (4 * d), (int) (16 * d), 0);
        android.widget.EditText filtro = new android.widget.EditText(ctx);
        filtro.setHint("🔎 Filtrar cuentas");
        filtro.setSingleLine(true);
        caja.addView(filtro);
        List<Integer> visibles = new ArrayList<>();
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(ctx, android.R.layout.simple_list_item_1, new ArrayList<>());
        Runnable aplicar = () -> {
            String[] palabras = A43_FiltroLista.normalizar(filtro.getText().toString()).trim().split("\\s+");
            visibles.clear();
            ad.clear();
            for (int i = 0; i < nombres.size(); i++) {
                String n = A43_FiltroLista.normalizar(nombres.get(i));
                boolean ok = true;
                for (String w : palabras) if (!w.isEmpty() && !n.contains(w)) { ok = false; break; }
                if (ok) { visibles.add(i); ad.add(nombres.get(i)); }
            }
            ad.notifyDataSetChanged();
        };
        ListView lv = new ListView(ctx);
        lv.setAdapter(ad);
        caja.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.5)));
        aplicar.run();
        filtro.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { aplicar.run(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("📒 Consultar cuenta")
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .create();
        lv.setOnItemClickListener((p, v, pos, id) -> {
            int i = visibles.get(pos);
            dlg.dismiss();
            alElegir.elegida(ids.get(i)[0], nombres.get(i));
        });
        dlg.show();
    }

    // ─────────────────────────────────────────────
    //  Utilidades
    // ─────────────────────────────────────────────

    private static int hoy() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.YEAR) * 10000 + (c.get(java.util.Calendar.MONTH) + 1) * 100
                + c.get(java.util.Calendar.DAY_OF_MONTH);
    }

    private static String fecha(int f) {
        if (f < 19000101) return "—";
        return (f % 100) + "/" + ((f / 100) % 100) + "/" + (f / 10000);
    }

    private static String fechaCorta(int f) {
        if (f < 19000101) return "—";
        return String.format(Locale.ROOT, "%02d/%02d/%02d", f % 100, (f / 100) % 100, (f / 10000) % 100);
    }

    /** Alto de la lista = suma de sus filas, sin pasar de max. */
    /**
     * ⭐ (15-dic, Jorge) Abre un documento existente en Edición de F1. Si F1 está a la vista se
     * abre ahí mismo; si no (conciliación desde F2), se navega a F1 y F1.onResume lo abre.
     */
    private static void abrirEnEdicion(Context ctx, String documento) {
        if (!(ctx instanceof androidx.fragment.app.FragmentActivity)) return;
        androidx.fragment.app.FragmentActivity act = (androidx.fragment.app.FragmentActivity) ctx;
        try {
            B_FRAGMENTS.F1_CrudDocumento f1 = f1Visible(act);
            if (f1 != null) {
                cerrarCuentasDialogo(f1);
                f1.abrirDocumentoEnEdicionYLuego(documento, () -> { });
                actualizarBotonVolver(act);
                return;
            }
            B_FRAGMENTS.F1_CrudDocumento.pendienteAbrirEnEdicion = documento;
            B_FRAGMENTS.F1_CrudDocumento.consultaAbiertaEnSesion = null;
            androidx.navigation.Navigation.findNavController(act, com.jj.appbalancev31.R.id.contenedor_fragments_f0_Xf)
                    .navigate(com.jj.appbalancev31.R.id.navf1);
        } catch (Exception ex) {
            B_FRAGMENTS.F1_CrudDocumento.pendienteAbrirEnEdicion = null;
            A1BASES.A47_Aviso.makeText(ctx, "No se pudo abrir el documento " + documento, Toast.LENGTH_SHORT).show();
        }
    }

    private static void ajustarAltoLista(ListView lv, BaseAdapter ad, int max) {
        int ancho = lv.getWidth();
        if (ancho <= 0) {
            // aún sin medir (recién abierta): se reintenta tras el primer dibujo
            if (lv.isAttachedToWindow() || lv.getTag() == null) {
                lv.setTag(Boolean.TRUE);
                lv.postDelayed(() -> { if (lv.getWidth() > 0) ajustarAltoLista(lv, ad, max); }, 60);
            }
            return;
        }
        int spec = View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY);
        int total = 0;
        for (int i = 0; i < ad.getCount() && total < max; i++) {
            View fila = ad.getView(i, null, lv);
            fila.measure(spec, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            total += fila.getMeasuredHeight();
        }
        int alto = Math.min(total, max);
        ViewGroup.LayoutParams lp = lv.getLayoutParams();
        if (lp.height != alto) {
            lp.height = alto;
            lv.setLayoutParams(lp);
        }
    }

    /** Celda de la tabla de líneas: ancho fijo en px, o 0 = el resto del renglón. */
    private static TextView celda(Context ctx, float d, int anchoPx, int gravedad) {
        TextView t = new TextView(ctx);
        t.setTextSize(15);
        t.setTextColor(Color.parseColor("#1A237E"));
        t.setGravity(gravedad | Gravity.CENTER_VERTICAL);
        t.setPadding((int) (4 * d), (int) (7 * d), (int) (4 * d), (int) (7 * d));
        if (anchoPx > 0) t.setSingleLine(true);
        t.setLayoutParams(anchoPx > 0
                ? new LinearLayout.LayoutParams(anchoPx, ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    /** "01/12" si es del año del corte; "01/12/25" si es de otro año. */
    private static String fechaFila(int f, int corte) {
        if (f < 19000101) return "—";
        String dm = String.format(Locale.ROOT, "%02d/%02d", f % 100, (f / 100) % 100);
        return f / 10000 == corte / 10000 ? dm : dm + "/" + String.format(Locale.ROOT, "%02d", (f / 10000) % 100);
    }

    private static TextView texto(Context ctx, int tam, String color) {
        TextView t = new TextView(ctx);
        t.setTextSize(tam);
        t.setTextColor(Color.parseColor(color));
        t.setPadding(0, 4, 0, 4);
        return t;
    }

    /** Opción de menú con el estilo verde de A34_MenuOpciones. */
    private static TextView opcion(Context ctx, String texto) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView b = new TextView(ctx);
        b.setText(texto);
        b.setTextSize(15);
        b.setTextColor(Color.BLACK);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        b.setPadding((int) (12 * d), (int) (8 * d), (int) (12 * d), (int) (8 * d));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, (int) (4 * d), 0, (int) (4 * d));
        b.setLayoutParams(p);
        return b;
    }

    private static Button boton(Context ctx, String texto) {
        Button b = new Button(ctx);
        b.setText(texto);
        b.setAllCaps(false);
        b.setBackgroundResource(com.jj.appbalancev31.R.drawable.bg_opcion_accion);
        float d = ctx.getResources().getDisplayMetrics().density;
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setTextSize(14);
        b.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, (int) (36 * d), 1f);
        p.setMargins((int) (4 * d), (int) (3 * d), (int) (4 * d), (int) (3 * d));
        b.setLayoutParams(p);
        return b;
    }
}
