package D_ADAPTERS;

import android.content.Context;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.jj.appbalancev31.R;

import java.util.ArrayList;

import A1BASES.A3_2_TipoTransaccionesGetsYSets;
//import a4.balance.R;

public class D_F3_1_AdaptadorTransaccionesInformes extends ArrayAdapter<A3_2_TipoTransaccionesGetsYSets> {

    private final Context contexto;

    private final ArrayList<A3_2_TipoTransaccionesGetsYSets> arrayListTipoPersonalizado;
    private ArrayList<A3_2_TipoTransaccionesGetsYSets> listDatos;

    ArrayList<A3_2_TipoTransaccionesGetsYSets> copyDelArrayList = new ArrayList<>();

    public D_F3_1_AdaptadorTransaccionesInformes(Context context, ArrayList<A3_2_TipoTransaccionesGetsYSets>
            arrayListTipoPersonalizado) {
        super(context, -1, arrayListTipoPersonalizado);
        this.contexto = context;
        this.arrayListTipoPersonalizado = arrayListTipoPersonalizado;
        this.copyDelArrayList.addAll(arrayListTipoPersonalizado);
        // ⭐ (28-nov, Jorge): cuentas con inventario, para la 3.ª columna 📊.
        try {
            android.database.sqlite.SQLiteDatabase db = new A1BASES.A1_1_AyudanteBD(context,
                    A1BASES.A1_1_AyudanteBD.balanceSqlite_String_PSF, null,
                    A1BASES.A1_1_AyudanteBD.version1BalanceSqlite_int_PSF).getReadableDatabase();
            try (android.database.Cursor c = db.rawQuery("SELECT Cuenta FROM cuentas WHERE con_inventario = 1", null)) {
                while (c.moveToNext()) cuentasConInventario.add(c.getString(0));
            } finally {
                db.close();
            }
        } catch (Exception ignorada) {
        }
    }

    private final java.util.Set<String> cuentasConInventario = new java.util.HashSet<>();

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {

        LayoutInflater inflater = (LayoutInflater) contexto
                .getSystemService(Context.LAYOUT_INFLATER_SERVICE);

        View inflarViews_View = inflater.inflate(R.layout.d_f3_1_adaptador_informes_columnas, parent, false);

        TextView vTlistItem_3 = (TextView) inflarViews_View.findViewById(R.id.c3_Cuenta_XTv);
        TextView vTlistItem_4 = (TextView) inflarViews_View.findViewById(R.id.c4_Signo_XTv);
        TextView vTlistItem_5 = (TextView) inflarViews_View.findViewById(R.id.c5_Valor_XTv);
        TextView vTlistItem_10 = (TextView) inflarViews_View.findViewById(R.id.c10_Grupo1_XTv);
        TextView vTlistItem_11 = (TextView) inflarViews_View.findViewById(R.id.c11_Grupo2_XTv);

        A3_2_TipoTransaccionesGetsYSets registroTD = arrayListTipoPersonalizado.get(position);

        vTlistItem_3.setText(""+registroTD.tipoTget_3CuentaMetodoEnA5());
        vTlistItem_4.setText(" "+registroTD.tipoTget_4MasMenosMetodoEnA5());
        //vTlistItem_5.setText(" $ "+vTlistItem_4.getText().toString()+" "+ Integer.toString(registroTD.tipoTget_5ValorMetodoEnA5()));
        // ⭐ (28-nov, Jorge): con separador de miles y negativos en rojo.
        int valor = registroTD.tipoTget_5ValorMetodoEnA5();
        vTlistItem_5.setText("$ " + A1BASES.A54_Dinero.texto(valor));
        A1BASES.A54_Dinero.letra(vTlistItem_5, android.util.TypedValue.COMPLEX_UNIT_SP, 15, 11);
        vTlistItem_5.setTextColor(android.graphics.Color.parseColor(valor < 0 ? "#C62828" : "#263238"));
        // ⭐ CAMBIO — v11 tanda 3 (parte B): esta columna (la única realmente visible de las 3
        // pantallas de lista — 70dp de ancho) mostraba Grupo1; ahora muestra el nombre de
        // tipo_cuenta (ver A21_OptimizedQuery.obtenerSumaNetoCuentaPorCuenta(), la consulta que
        // alimenta este Informe — ya traía Grupo1/Grupo2 vía JOIN a "cuentas", se le agregó un
        // segundo JOIN a "tipo_cuenta"). Null-safe: puede no haber tipo_cuenta_id asignado.
        String tipoCuentaNombre = registroTD.tipoTget_17TipoCuentaNombreMetodoEnA5();
        vTlistItem_10.setText(" " + (tipoCuentaNombre == null ? "" : tipoCuentaNombre));
        // ⭐ CAMBIO — v11 tanda 3 (parte B): Grupo2 ya no tiene un campo sucesor único (se divide
        // en corriente/no-corriente y conciliable/no-conciliable en el modelo maduro) — se deja
        // en blanco. Esta columna ya estaba con ancho 0dp/weight 0 (invisible) antes de este
        // cambio, así que tampoco tiene efecto visible.
        vTlistItem_11.setText("");

        // ⭐ NUEVO (31-oct): la columna "Tipo cuenta" ya no se muestra — el tipo queda como
        // subtítulo de su grupo (pedido de Jorge). El dato sigue cargado (la búsqueda lo usa).
        vTlistItem_10.setVisibility(View.GONE);
        vTlistItem_11.setVisibility(View.GONE);

        // ⭐ NUEVO (31-oct): filas de agrupación del balance clasificado — subtítulo arriba de
        // cada grupo y Total abajo, en negrita, sin signo, con tonos AZULES (distintos del lila
        // del resumen de liquidez, para que no se asocien): más oscuro cuanto más alto el nivel
        // (tipo < clasificación < clase).
        // ⭐ (28-nov, Jorge): 📊 en las cuentas con inventario abre el Informe de inventario.
        TextView informe_XTv = (TextView) inflarViews_View.findViewById(R.id.informeInventario_XTv);
        if (informe_XTv != null) {
            boolean conInventario = !registroTD.esFilaSubtotal()
                    && cuentasConInventario.contains(registroTD.tipoTget_3CuentaMetodoEnA5());
            informe_XTv.setVisibility(conInventario ? View.VISIBLE : View.INVISIBLE);
            if (conInventario) {
                informe_XTv.setOnClickListener(v -> A1BASES.A40_InformeInventario.mostrar(contexto));
            }
        }

        // ⭐ REDISEÑO (28-nov, Jorge): filas de agrupación en tonos azules, la fila entera (no
        // celda por celda), más oscuro cuanto más alto el nivel (tipo < clasificación < clase).
        View fila = inflarViews_View.findViewById(R.id.relativeLayout1);
        if (registroTD.esFilaSubtotal()) {
            vTlistItem_4.setText("");
            vTlistItem_3.setTypeface(null, android.graphics.Typeface.BOLD);
            vTlistItem_5.setTypeface(null, android.graphics.Typeface.BOLD);
            if (registroTD.esEncabezadoGrupo) {
                vTlistItem_5.setText("");
                // ⭐ (28-nov, Jorge): los NOMBRES de clase (ACTIVO, PASIVO…) y de clasificación
                // (Activo corriente…) van centrados a todo el ancho; tipos y totales, igual.
                if (registroTD.nivelSubtotal >= 2) {
                    vTlistItem_5.setVisibility(View.GONE);
                    View col = inflarViews_View.findViewById(R.id.columnaInforme_XFl);
                    if (col != null) col.setVisibility(View.GONE);
                    vTlistItem_3.setGravity(android.view.Gravity.CENTER);
                }
            }
            String fondo = registroTD.nivelSubtotal == 3 ? "#90CAF9"
                    : registroTD.nivelSubtotal == 2 ? "#BBDEFB" : "#E3F2FD";
            String texto = registroTD.nivelSubtotal == 3 ? "#0D2B5E" : "#0D47A1";
            if (fila != null) fila.setBackgroundColor(android.graphics.Color.parseColor(fondo));
            vTlistItem_3.setTextColor(android.graphics.Color.parseColor(texto));
            if (registroTD.tipoTget_5ValorMetodoEnA5() >= 0) {
                vTlistItem_5.setTextColor(android.graphics.Color.parseColor(texto));
            }
        } else if (fila != null) {
            fila.setBackgroundColor(android.graphics.Color.WHITE);
        }

        return inflarViews_View;
    }

    public void getFilter(Editable s) {
    }

    public void filtrarPorTextoExcrito(String texto) {
        arrayListTipoPersonalizado.clear();

        if (texto.length() == 0) {
            arrayListTipoPersonalizado.addAll(copyDelArrayList);
        } else {
            // Convertir el texto ingresado a minúsculas
            String textoLower = texto.toLowerCase();

            for (A3_2_TipoTransaccionesGetsYSets listaDelaCopia : copyDelArrayList) {
                // ⭐ NUEVO (31-oct): al buscar se muestran solo cuentas, no subtotales.
                if (listaDelaCopia.esFilaSubtotal()) continue;
                // Convertir los valores a minúsculas antes de comparar
                // ⭐ CAMBIO — v11 tanda 3 (parte B): antes buscaba también en Grupo1/Grupo2
                // (tipoT_10BalanceItems_String/tipoT_11BalanceItemsClassification_String) — ahora
                // busca en tipo_cuenta_nombre, que es lo que la columna realmente muestra desde
                // este mismo cambio. Null-safe (a diferencia de Grupo1/Grupo2, tipo_cuenta_nombre
                // puede no estar asignado).
                if (listaDelaCopia.tipoT_3Accout_String.toLowerCase().contains(textoLower)
                        || (A1BASES.A54_Dinero.texto(listaDelaCopia.tipoT_5Value_Integer) + " " + A1BASES.A54_Dinero.csv(listaDelaCopia.tipoT_5Value_Integer).replace('.', ',')).contains(textoLower)
                        || (listaDelaCopia.tipoT_17TipoCuentaNombre_String != null
                            && listaDelaCopia.tipoT_17TipoCuentaNombre_String.toLowerCase().contains(textoLower))) {

                    arrayListTipoPersonalizado.add(listaDelaCopia);
                }
            }
        }
        notifyDataSetChanged();
    }

}
