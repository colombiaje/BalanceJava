package A1BASES;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

import androidx.appcompat.app.AlertDialog;

/**
 * A13_HistorialInventarioDialogo — Tanda 5 (1-oct, pedido de Jorge): historial básico de
 * movimientos de inventario de una cuenta, con su saldo acumulado después de cada uno.
 *
 * A propósito, DELIBERADAMENTE básico (palabras de Jorge: "aunque básico y perfeccionable
 * después") — una sola tabla cronológica con todos los artículos de la cuenta mezclados
 * (columna "Artículo" los distingue), en vez de una pantalla nueva con pestañas por artículo,
 * gráficas, filtros de fecha, etc. Reutiliza el mismo patrón que A9_VisorTablasDialogo
 * (AlertDialog + TableLayout dentro de Scroll/HorizontalScrollView) en vez de crear un
 * Fragment nuevo, por ser la forma más simple de mostrar una tabla de solo lectura.
 *
 * El saldo acumulado (unidades y costo) se recalcula en memoria, en Java, iterando las filas
 * en orden cronológico (transaccion_id ASC, que por ser AUTOINCREMENT equivale a orden de
 * inserción) y acumulando POR ARTÍCULO (item_id) — igual criterio que
 * A12_InventarioHelper.obtenerSaldoInventario (SUM simple sobre todas las filas del artículo,
 * sin cadena de dependencias entre filas), pero mostrando el saldo tras CADA fila en vez de
 * solo el total final.
 */
public class A13_HistorialInventarioDialogo {

    private static final class SaldoAcumulado {
        long unidades = 0;
        long costo = 0;
    }

    /** Una fila del historial, ya con su saldo acumulado calculado. */
    private static final class FilaHistorial {
        String fecha;
        String documento;
        String articulo;
        long unidades;       // con signo: + entrada, - salida
        long costoMovimiento; // con signo, igual que unidades
        double precioInformativo;
        long saldoUnidadesDespues;
        long saldoCostoDespues;
        int decimales; // ⭐ (26-nov, BD v33)
    }

    /**
     * Consulta y muestra el historial de la cuenta en un AlertDialog. Pensado para llamarse
     * desde un click listener (ver F2_Cuentas) — hace la consulta en el hilo de UI, pero el
     * volumen esperado (movimientos de inventario de una sola cuenta) es pequeño, consistente
     * con el resto de consultas "básicas" de la app que tampoco usan hilos aparte.
     */
    public void mostrar(Context context, long cuentaId, String nombreCuenta) {
        mostrar(context, cuentaId, nombreCuenta, null, null);
    }

    /**
     * ⭐ NUEVO — Tanda 6 (31-oct, pedido de Jorge): mismo historial, pero solo de UN artículo
     * (itemIdFiltro), para abrirlo con un toque desde la lista de artículos
     * (A14_ListaArticulosDialogo). Con itemIdFiltro null se comporta exactamente igual que
     * antes (todos los artículos de la cuenta). El saldo acumulado se sigue calculando por
     * artículo, así que filtrar no cambia ningún valor de las filas que se muestran.
     */
    public void mostrar(Context context, long cuentaId, String nombreCuenta,
                        Long itemIdFiltro, String nombreArticulo) {
        if (context == null) return;

        java.util.List<FilaHistorial> filas = consultarHistorial(context, cuentaId, itemIdFiltro);

        ScrollView scrollVertical = new ScrollView(context);
        TableLayout tabla = new TableLayout(context);
        tabla.setPadding(12, 12, 12, 12);

        tabla.addView(filaEncabezado(context));

        if (filas.isEmpty()) {
            TableRow vacio = new TableRow(context);
            TextView aviso = new TextView(context);
            aviso.setText(itemIdFiltro != null
                    ? "Este artículo todavía no tiene movimientos de inventario registrados."
                    : "Esta cuenta todavía no tiene movimientos de inventario registrados.");
            aviso.setPadding(8, 16, 8, 16);
            vacio.addView(aviso);
            tabla.addView(vacio);
        } else {
            boolean colorAlterno = false;
            for (FilaHistorial f : filas) {
                tabla.addView(filaDatos(context, f, colorAlterno));
                colorAlterno = !colorAlterno;
            }
        }

        HorizontalScrollView scrollHorizontal = new HorizontalScrollView(context);
        scrollHorizontal.addView(tabla);

        // ⭐ NUEVO (26-nov, Jorge, opción B): saldo contable vs costo del inventario de la cuenta.
        long[] k;
        SQLiteDatabase dbk = new A1_1_AyudanteBD(context, A1_1_AyudanteBD.balanceSqlite_String_PSF, null,
                A1_1_AyudanteBD.version1BalanceSqlite_int_PSF).getReadableDatabase();
        try {
            k = new A12_InventarioHelper().comparacionContableInventario(dbk, cuentaId);
        } finally {
            dbk.close();
        }
        final long diferencia = k[0] - k[1];
        TextView resumen = new TextView(context);
        resumen.setPadding(24, 8, 24, 0);
        resumen.setText("Contable " + k[0] + " · Inventario " + k[1]
                + (diferencia == 0 ? " · ✓ cuadra" : " · Diferencia " + diferencia)
                + (k[2] > 0 ? "\n" + k[2] + " líneas pendientes (📦): la diferencia aún no es definitiva." : ""));
        android.widget.LinearLayout contenido = new android.widget.LinearLayout(context);
        contenido.setOrientation(android.widget.LinearLayout.VERTICAL);
        contenido.addView(resumen);
        contenido.addView(scrollHorizontal);
        scrollVertical.addView(contenido);

        AlertDialog.Builder b = new AlertDialog.Builder(context)
                .setCustomTitle(A49_Calculadora.titulo(context, "Historial de inventario — " + nombreCuenta
                        + (nombreArticulo != null ? " / " + nombreArticulo : ""))) // ⭐ (11-dic) 🧮
                .setView(scrollVertical)
                .setPositiveButton("Cerrar", null);
        if (diferencia != 0 && k[2] == 0) {
            b.setNeutralButton("⚖ Ajustar diferencia", (d, w) -> ajustarDiferencia(context, cuentaId, nombreCuenta, k));
        }
        b.show();
    }

    /** ⭐ (26-nov, Jorge, opción B): documento de ajuste de hoy, cuenta vs contrapartida. */
    private void ajustarDiferencia(Context context, long cuentaId, String nombreCuenta, long[] k) {
        long diferencia = k[0] - k[1];
        SQLiteDatabase db = new A1_1_AyudanteBD(context, A1_1_AyudanteBD.balanceSqlite_String_PSF, null,
                A1_1_AyudanteBD.version1BalanceSqlite_int_PSF).getWritableDatabase();
        final java.util.List<Long> ids = new java.util.ArrayList<>();
        java.util.List<String> nombres = new java.util.ArrayList<>();
        int preferida = 0;
        try (Cursor c = db.rawQuery("SELECT cuenta_id, Cuenta FROM cuentas WHERE cuenta_id <> ?"
                + " ORDER BY Cuenta COLLATE NOCASE", new String[]{String.valueOf(cuentaId)})) {
            while (c.moveToNext()) {
                if (c.getString(1) != null && c.getString(1).toLowerCase(java.util.Locale.ROOT)
                        .contains("rentabilidad sana")) preferida = ids.size();
                ids.add(c.getLong(0));
                nombres.add(c.getString(1));
            }
        }
        android.widget.Spinner sp = new android.widget.Spinner(context, android.widget.Spinner.MODE_DIALOG);
        sp.setAdapter(new android.widget.ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, nombres));
        sp.setSelection(preferida);
        TextView t = new TextView(context);
        t.setText("Saldo contable " + k[0] + " y costo del inventario " + k[1] + ".\n\n"
                + "Se crea un documento con fecha de hoy:\n"
                + "  • " + nombreCuenta + ": " + (-diferencia) + "\n"
                + "  • contrapartida: " + diferencia + " (" + (diferencia > 0 ? "pérdida" : "ganancia")
                + " en cambio realizada)\n\nContrapartida:");
        android.widget.LinearLayout caja = new android.widget.LinearLayout(context);
        caja.setOrientation(android.widget.LinearLayout.VERTICAL);
        caja.setPadding(48, 16, 48, 0);
        caja.addView(t);
        caja.addView(sp);
        new AlertDialog.Builder(context)
                .setTitle("⚖ Ajustar diferencia — " + nombreCuenta)
                .setView(caja)
                .setNegativeButton("Cancelar", (d, w) -> db.close())
                .setPositiveButton("Crear ajuste", (d, w) -> {
                    try {
                        String doc = new A12_InventarioHelper().crearAjusteCosto(db, cuentaId,
                                ids.get(sp.getSelectedItemPosition()));
                        new AlertDialog.Builder(context)
                                .setTitle("✓ Ajuste creado")
                                .setMessage("Documento " + doc + ": " + nombreCuenta + " " + (-diferencia)
                                        + " y " + nombres.get(sp.getSelectedItemPosition()) + " " + diferencia
                                        + ".\nAhora contable = inventario = " + k[1] + ".")
                                .setPositiveButton("Entendido", null)
                                .show();
                    } catch (Exception e) {
                        A1BASES.A47_Aviso.makeText(context, e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
                    } finally {
                        db.close();
                    }
                })
                .show();
    }

    private TableRow filaEncabezado(Context context) {
        TableRow fila = new TableRow(context);
        fila.setBackgroundColor(Color.parseColor("#AF87F6"));
        String[] titulos = {
                "Fecha", "Documento", "Artículo", "Unidades",
                "Saldo unid.", "Costo movto.", "Precio movto.",
                "Saldo " + A1_1_AyudanteBD.monedaConfigurada(context), // ⭐ (12-nov) antes "Saldo COP" fijo
                "Precio prom." // ⭐ (26-nov, Jorge): saldo en pesos ÷ saldo en unidades
        };
        for (String titulo : titulos) {
            TextView tv = new TextView(context);
            tv.setText(titulo);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setTextColor(Color.WHITE);
            tv.setPadding(12, 8, 12, 8);
            tv.setGravity(Gravity.CENTER);
            fila.addView(tv);
        }
        return fila;
    }

    private TableRow filaDatos(Context context, FilaHistorial f, boolean colorAlterno) {
        TableRow fila = new TableRow(context);
        fila.setBackgroundColor(colorAlterno ? Color.parseColor("#F4D7F5") : Color.parseColor("#FDFDF9"));
        String[] valores = {
                f.fecha != null ? f.fecha : "",
                f.documento != null ? f.documento : "",
                f.articulo != null ? f.articulo : "",
                A12_InventarioHelper.formatear(f.unidades, f.decimales),
                A12_InventarioHelper.formatear(f.saldoUnidadesDespues, f.decimales),
                String.valueOf(f.costoMovimiento),
                // ⭐ (26-nov, Jorge): siempre con 3 decimales (antes 3.7 en vez de 3.700).
                String.format(java.util.Locale.US, "%.3f", f.precioInformativo),
                String.valueOf(f.saldoCostoDespues),
                f.saldoUnidadesDespues > 0
                        ? String.format(java.util.Locale.US, "%.3f", A12_InventarioHelper.precioPorUnidad(
                                f.saldoCostoDespues, f.saldoUnidadesDespues, f.decimales))
                        : "—"
        };
        for (String valor : valores) {
            TextView tv = new TextView(context);
            tv.setText(valor);
            tv.setPadding(12, 6, 12, 6);
            tv.setGravity(Gravity.CENTER);
            fila.addView(tv);
        }
        return fila;
    }

    private java.util.List<FilaHistorial> consultarHistorial(Context context, long cuentaId,
                                                             Long itemIdFiltro) {
        java.util.List<FilaHistorial> resultado = new java.util.ArrayList<>();

        A1_1_AyudanteBD helper = new A1_1_AyudanteBD(
                context,
                A1_1_AyudanteBD.balanceSqlite_String_PSF,
                null,
                A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        SQLiteDatabase db = helper.getReadableDatabase();

        Map<Long, SaldoAcumulado> saldoPorArticulo = new HashMap<>();

        Cursor c = db.rawQuery(
                "SELECT t.transaccion_id, t.c7_FechaYhora, t.c1_Documento, " +
                        "       i.item_id, i.nombre, ti.unidades, ti.costo_total, ti.precio_unitario, IFNULL(i.decimales, 0) " +
                        "FROM transacciones_inventario ti " +
                        "JOIN transacciones t ON t.transaccion_id = ti.transaccion_id " +
                        "JOIN v_items_inventario i ON i.item_id = ti.item_id " + // ⭐ v45 catálogo
                        "WHERE i.cuenta_id = ? " +
                        "ORDER BY t.transaccion_id ASC",
                new String[]{String.valueOf(cuentaId)});
        try {
            while (c.moveToNext()) {
                long itemId = c.getLong(3);
                SaldoAcumulado saldo = saldoPorArticulo.get(itemId);
                if (saldo == null) {
                    saldo = new SaldoAcumulado();
                    saldoPorArticulo.put(itemId, saldo);
                }

                FilaHistorial f = new FilaHistorial();
                f.fecha = c.getString(1);
                f.documento = c.getString(2);
                f.articulo = c.getString(4);
                f.unidades = c.getLong(5);
                f.costoMovimiento = c.getLong(6);
                f.precioInformativo = c.getDouble(7);
                f.decimales = c.getInt(8);

                saldo.unidades += f.unidades;
                saldo.costo += f.costoMovimiento;
                f.saldoUnidadesDespues = saldo.unidades;
                f.saldoCostoDespues = saldo.costo;

                if (itemIdFiltro == null || itemIdFiltro == itemId) {
                    resultado.add(f);
                }
            }
        } finally {
            c.close();
            db.close();
        }

        return resultado;
    }
}
