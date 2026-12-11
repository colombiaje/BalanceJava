package A1BASES;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * ⭐ (11-dic, Jorge, BD v45) 📚 Catálogo general de artículos.
 *
 * Como las cuentas: el artículo es un objeto con identidad propia (nombre, unidad, decimales,
 * activo) y vive solo en la tabla "articulos". Las cuentas no crean artículos: los toman del
 * catálogo (items_inventario = relación cuenta + artículo; de ella cuelgan el kárdex y el costo
 * promedio de cada cuenta, que es una bodega). Aquí se crea, renombra, cambian decimales (solo
 * sin movimientos en ninguna cuenta), activa/desactiva y elimina (solo si ninguna cuenta lo usa);
 * y se reasigna el artículo de una cuenta a otro del catálogo. Nunca hay dos artículos con el
 * mismo nombre (sin importar mayúsculas, tildes ni espacios).
 */
public final class A48_CatalogoArticulos {

    private static final String PREFS = "catalogo_articulos";

    private A48_CatalogoArticulos() {}

    private static SQLiteDatabase abrir(Context ctx) {
        return new A1_1_AyudanteBD(ctx, A1_1_AyudanteBD.balanceSqlite_String_PSF, null,
                A1_1_AyudanteBD.version1BalanceSqlite_int_PSF).getWritableDatabase();
    }

    private static String etiqueta(String nombre, String unidad) {
        return nombre + (unidad == null || unidad.isEmpty() ? "" : " (" + unidad + ")");
    }

    public static long articuloDeItem(SQLiteDatabase db, long itemId) {
        try (Cursor c = db.rawQuery("SELECT articulo_id FROM items_inventario WHERE item_id = ?",
                new String[]{String.valueOf(itemId)})) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    /** Renombra un artículo del catálogo (unidad null = no cambia). Devuelve un error para el usuario, o null. */
    public static String renombrar(SQLiteDatabase db, long articuloId, String nombre, String unidad) {
        String n = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) return "Falta el nombre.";
        long otro = A1_1_AyudanteBD.buscarArticulo(db, n);
        if (otro > 0 && otro != articuloId) return "Ya existe el artículo \"" + n + "\" en el catálogo.";
        android.content.ContentValues v = new android.content.ContentValues();
        v.put("nombre", n);
        if (unidad != null) v.put("unidad", unidad.trim());
        db.update("articulos", v, "articulo_id = ?", new String[]{String.valueOf(articuloId)});
        return null;
    }

    /** Catálogo: {id, nombre, unidad, decimales, activo, cuentas que lo usan}. */
    private static List<Object[]> catalogo(SQLiteDatabase db) {
        List<Object[]> l = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT a.articulo_id, a.nombre, a.unidad, a.decimales, a.activo,"
                + " (SELECT COUNT(*) FROM items_inventario i WHERE i.articulo_id = a.articulo_id)"
                + " FROM articulos a ORDER BY a.nombre COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                l.add(new Object[]{c.getLong(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5)});
            }
        }
        return l;
    }

    // ─────────────────────────────────────────────
    //  📚 Pantalla del catálogo
    // ─────────────────────────────────────────────

    public static void mostrarCatalogo(Context ctx) {
        List<Object[]> cat = catalogo(abrir(ctx));
        String[] filas = new String[cat.size() + 2];
        filas[0] = "➕ Nuevo artículo";
        filas[1] = "🔗 Reasignar el artículo de una cuenta";
        for (int i = 0; i < cat.size(); i++) {
            Object[] a = cat.get(i);
            filas[i + 2] = etiqueta((String) a[1], (String) a[2]) + "\n      " + a[3] + " decimales · "
                    + a[5] + " cuenta(s)" + ((Integer) a[4] == 1 ? "" : " · ⏸ inactivo");
        }
        new AlertDialog.Builder(ctx).setCustomTitle(A49_Calculadora.titulo(ctx, "📚 Artículos (catálogo general)"))
                .setItems(filas, (d, w) -> {
                    if (w == 0) nuevo(ctx, id -> mostrarCatalogo(ctx));
                    else if (w == 1) reasignar(ctx);
                    else opciones(ctx, cat.get(w - 2));
                })
                .setPositiveButton("Cerrar", null)
                .show();
    }

    private static void opciones(Context ctx, Object[] a) {
        long id = (Long) a[0];
        boolean activo = (Integer) a[4] == 1;
        String[] op = {"✏ Renombrar", "🔢 Decimales", activo ? "⏸ Desactivar" : "▶ Activar",
                "🏦 Cuentas que lo usan", "🗑 Eliminar del catálogo"};
        new AlertDialog.Builder(ctx).setTitle(etiqueta((String) a[1], (String) a[2]))
                .setItems(op, (d, w) -> {
                    SQLiteDatabase db = abrir(ctx);
                    switch (w) {
                        case 0:
                            pedirNombre(ctx, "✏ Renombrar (cambia en todas las cuentas)", (String) a[1], (String) a[2],
                                    false, (n, u, dec) -> {
                                        String e = renombrar(abrir(ctx), id, n, u);
                                        if (e != null) A47_Aviso.makeText(ctx, e, Toast.LENGTH_LONG).show();
                                        mostrarCatalogo(ctx);
                                    });
                            break;
                        case 1:
                            if (A12_InventarioHelper.articuloTieneMovimientos(db, id)) {
                                aviso(ctx, "Ya tiene movimientos: sus decimales no se pueden cambiar.");
                                return;
                            }
                            Spinner sp = A38_InventarioPendienteDialogo.spinnerDecimales(ctx);
                            sp.setSelection((Integer) a[3]);
                            new AlertDialog.Builder(ctx).setTitle("🔢 Decimales (todas las cuentas)").setView(sp)
                                    .setPositiveButton("Guardar", (dd, ww) -> {
                                        A12_InventarioHelper.cambiarDecimalesArticulo(abrir(ctx), id, sp.getSelectedItemPosition());
                                        mostrarCatalogo(ctx);
                                    })
                                    .setNegativeButton("Cancelar", (dd, ww) -> mostrarCatalogo(ctx)).show();
                            break;
                        case 2:
                            db.execSQL("UPDATE articulos SET activo = ? WHERE articulo_id = ?", new Object[]{activo ? 0 : 1, id});
                            mostrarCatalogo(ctx);
                            break;
                        case 3:
                            StringBuilder sb = new StringBuilder();
                            try (Cursor c = db.rawQuery("SELECT cu.Cuenta FROM items_inventario i JOIN cuentas cu"
                                    + " ON cu.cuenta_id = i.cuenta_id WHERE i.articulo_id = ? ORDER BY cu.Cuenta",
                                    new String[]{String.valueOf(id)})) {
                                while (c.moveToNext()) sb.append("• ").append(c.getString(0)).append('\n');
                            }
                            aviso(ctx, sb.length() == 0 ? "Ninguna cuenta lo usa todavía." : sb.toString());
                            break;
                        default:
                            if ((Integer) a[5] > 0) {
                                aviso(ctx, "Lo usan " + a[5] + " cuenta(s): primero quítalo de ellas (Ver artículos).");
                                return;
                            }
                            db.delete("articulos", "articulo_id = ?", new String[]{String.valueOf(id)});
                            mostrarCatalogo(ctx);
                    }
                })
                .setNegativeButton("Volver", (d, w) -> mostrarCatalogo(ctx))
                .show();
    }

    private static void aviso(Context ctx, String msg) {
        new AlertDialog.Builder(ctx).setMessage(msg)
                .setPositiveButton("Volver", (d, w) -> mostrarCatalogo(ctx)).show();
    }

    public interface AlCrear { void creado(long articuloId); }

    /** ➕ Artículo nuevo del catálogo: abre vacío y nunca duplica (ofrece el existente). */
    public static void nuevo(Context ctx, AlCrear al) {
        pedirNombre(ctx, "➕ Nuevo artículo del catálogo", "", "", true, (n, u, dec) -> {
            SQLiteDatabase db = abrir(ctx);
            long existe = A1_1_AyudanteBD.buscarArticulo(db, n);
            if (existe > 0) {
                new AlertDialog.Builder(ctx).setTitle("Ya existe")
                        .setMessage("El catálogo ya tiene ese artículo. ¿Usar el existente?")
                        .setPositiveButton("Usar el existente", (d, w) -> al.creado(existe))
                        .setNegativeButton("Cancelar", null).show();
                return;
            }
            al.creado(A1_1_AyudanteBD.articuloDelCatalogo(db, n, u, dec));
        });
    }

    /** Elegir del catálogo un artículo para la cuenta (o crearlo ahí mismo). */
    public static void elegirParaCuenta(Context ctx, long cuentaId, String nombreCuenta, Runnable despues) {
        List<Object[]> cat = new ArrayList<>();
        try (Cursor c = abrir(ctx).rawQuery("SELECT a.articulo_id, a.nombre, a.unidad FROM articulos a WHERE a.activo = 1"
                + " AND a.articulo_id NOT IN (SELECT articulo_id FROM items_inventario WHERE cuenta_id = ?)"
                + " ORDER BY a.nombre COLLATE NOCASE", new String[]{String.valueOf(cuentaId)})) {
            while (c.moveToNext()) cat.add(new Object[]{c.getLong(0), c.getString(1), c.getString(2)});
        }
        String[] op = new String[cat.size() + 1];
        op[0] = "➕ Nuevo artículo del catálogo";
        for (int i = 0; i < cat.size(); i++) op[i + 1] = etiqueta((String) cat.get(i)[1], (String) cat.get(i)[2]);
        AlCrear agregar = id -> {
            try {
                new A12_InventarioHelper().agregarArticuloACuenta(abrir(ctx), cuentaId, id);
                A47_Aviso.makeText(ctx, "✓ Agregado a " + nombreCuenta, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                A47_Aviso.makeText(ctx, e.getMessage(), Toast.LENGTH_LONG).show();
            }
            if (despues != null) despues.run();
        };
        new AlertDialog.Builder(ctx).setTitle("📚 Agregar a \"" + nombreCuenta + "\"")
                .setItems(op, (d, w) -> {
                    if (w == 0) nuevo(ctx, agregar);
                    else agregar.creado((Long) cat.get(w - 1)[0]);
                })
                .setNegativeButton("Cancelar", null).show();
    }

    // ─────────────────────────────────────────────
    //  🔗 Reasignar el artículo de una cuenta
    // ─────────────────────────────────────────────

    private static void reasignar(Context ctx) {
        List<Object[]> items = new ArrayList<>(); // {item_id, cuenta_id, cuenta, articulo, decimales, articulo_id}
        try (Cursor c = abrir(ctx).rawQuery("SELECT i.item_id, i.cuenta_id, cu.Cuenta, i.nombre, i.decimales, i.articulo_id"
                + " FROM v_items_inventario i JOIN cuentas cu ON cu.cuenta_id = i.cuenta_id"
                + " ORDER BY cu.Cuenta COLLATE NOCASE, i.nombre COLLATE NOCASE", null)) {
            while (c.moveToNext()) items.add(new Object[]{c.getLong(0), c.getLong(1), c.getString(2), c.getString(3),
                    c.getInt(4), c.getLong(5)});
        }
        String[] op = new String[items.size()];
        for (int i = 0; i < items.size(); i++) op[i] = items.get(i)[2] + " · " + items.get(i)[3];
        new AlertDialog.Builder(ctx).setTitle("🔗 ¿Qué artículo de qué cuenta?")
                .setItems(op, (d, w) -> {
                    Object[] it = items.get(w);
                    List<Object[]> cat = catalogo(abrir(ctx));
                    List<Object[]> validos = new ArrayList<>();
                    for (Object[] a : cat) {
                        // misma escala (los movimientos guardan unidades con esos decimales)
                        if (((Long) a[0]).longValue() != ((Long) it[5]).longValue()
                                && ((Integer) a[3]).intValue() == ((Integer) it[4]).intValue()) validos.add(a);
                    }
                    if (validos.isEmpty()) {
                        aviso(ctx, "No hay otro artículo con " + it[4] + " decimales en el catálogo.");
                        return;
                    }
                    String[] destinos = new String[validos.size()];
                    for (int i = 0; i < validos.size(); i++) destinos[i] = etiqueta((String) validos.get(i)[1], (String) validos.get(i)[2]);
                    new AlertDialog.Builder(ctx).setTitle(it[2] + " · " + it[3] + " →")
                            .setItems(destinos, (dd, ww) -> {
                                SQLiteDatabase db = abrir(ctx);
                                long destino = (Long) validos.get(ww)[0];
                                try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM items_inventario WHERE cuenta_id = ? AND articulo_id = ?",
                                        new String[]{String.valueOf(it[1]), String.valueOf(destino)})) {
                                    if (c.moveToFirst() && c.getInt(0) > 0) {
                                        aviso(ctx, it[2] + " ya usa ese artículo.");
                                        return;
                                    }
                                }
                                db.execSQL("UPDATE items_inventario SET articulo_id = ? WHERE item_id = ?", new Object[]{destino, it[0]});
                                mostrarCatalogo(ctx);
                            })
                            .setNegativeButton("Volver", (dd, ww) -> mostrarCatalogo(ctx)).show();
                })
                .setNegativeButton("Volver", (d, w) -> mostrarCatalogo(ctx))
                .show();
    }

    // ─────────────────────────────────────────────
    //  Una sola vez tras la migración: cómo quedó
    // ─────────────────────────────────────────────

    public static void ofrecerSiPendiente(Context ctx) {
        if (ctx == null) return;
        SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (p.getBoolean("resumen_v45_visto", false)) return;
        StringBuilder sb = new StringBuilder();
        try (Cursor c = abrir(ctx).rawQuery("SELECT a.nombre, a.unidad, GROUP_CONCAT(cu.Cuenta, ', ')"
                + " FROM articulos a JOIN items_inventario i ON i.articulo_id = a.articulo_id"
                + " JOIN cuentas cu ON cu.cuenta_id = i.cuenta_id GROUP BY a.articulo_id ORDER BY a.nombre", null)) {
            while (c.moveToNext()) {
                sb.append("• ").append(etiqueta(c.getString(0), c.getString(1))).append(": ").append(c.getString(2)).append('\n');
            }
        } catch (Exception e) {
            return; // base aún sin catálogo: se intenta otra vez
        }
        p.edit().putBoolean("resumen_v45_visto", true).apply();
        if (sb.length() == 0) return;
        new AlertDialog.Builder(ctx).setTitle("📚 Catálogo general de artículos")
                .setMessage("Cada artículo existe una sola vez y las cuentas lo usan:\n\n" + sb
                        + "\nSe administra en Cuentas › 📚.")
                .setPositiveButton("Ver catálogo", (d, w) -> mostrarCatalogo(ctx))
                .setNegativeButton("Cerrar", null).show();
    }

    // ─────────────────────────────────────────────
    //  Formulario
    // ─────────────────────────────────────────────

    private interface AlNombre { void listo(String nombre, String unidad, int decimales); }

    private static void pedirNombre(Context ctx, String titulo, String nombre, String unidad, boolean conDecimales,
                                    AlNombre al) {
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * ctx.getResources().getDisplayMetrics().density);
        caja.setPadding(pad, pad / 2, pad, 0);
        EditText n = new EditText(ctx);
        n.setHint("Nombre (p. ej. Dolar digital)");
        n.setText(nombre);
        n.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText u = new EditText(ctx);
        u.setHint("Unidad (opcional; p. ej. acciones)");
        u.setText(unidad);
        u.setInputType(InputType.TYPE_CLASS_TEXT);
        caja.addView(n);
        caja.addView(u);
        Spinner sp = null;
        if (conDecimales) {
            sp = A38_InventarioPendienteDialogo.spinnerDecimales(ctx);
            caja.addView(sp);
        }
        final Spinner dec = sp;
        new AlertDialog.Builder(ctx).setTitle(titulo).setView(caja)
                .setPositiveButton("Guardar", (d, w) -> {
                    String nn = n.getText().toString().trim();
                    if (nn.isEmpty()) {
                        A47_Aviso.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    al.listo(nn, u.getText().toString().trim(), dec == null ? 0 : dec.getSelectedItemPosition());
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
