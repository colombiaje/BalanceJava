package B_FRAGMENTS;


import static A1BASES.A1_1_AyudanteBD.balanceSqlite_String_PSF;
import static A1BASES.A1_1_AyudanteBD.version1BalanceSqlite_int_PSF;

import android.content.DialogInterface;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.jj.appbalancev31.R;

import org.apache.http.util.TextUtils;

import java.util.ArrayList;

import A1BASES.A11_AuditoriaClasificacionDialogo;
import A1BASES.A1_1_AyudanteBD;
import A1BASES.A3_2_TipoTransaccionesGetsYSets;
import A1BASES.A99_MetodosVarios;
import A2QueryBD.A22_QueryManager;
import A2QueryBD.A23_QueryResult;
import D_ADAPTERS.D_F3_1_AdaptadorTransaccionesInformes;
//import a4.balance.R;

public class F3_1_VerInformePrincipal extends Fragment {

    Button cleanPasteQueryAccount_XChB;
    private boolean isCopyMode = true;
    private String copiedText = "";
    EditText buscar_XTv;

    //Seccion 1 declaracion de variables e instancias

    //Variables xml
    LinearLayout envolventeEncabezado_XLl;
    ListView todasLasTransacciones_XLv;

    //Instancias
    A1_1_AyudanteBD ayudanteBD_Class;
    A22_QueryManager a22QueryManager;
    SQLiteDatabase sqLiteDatabase_Abstracta;
    //Views
    Spinner consultaPorCuentaYFechaEnOtroFragment_XSp;
    TextView valorRecibidoResultadoCalculadora_XTv;
    F6_Calculadora calculadora_Fragment;
    RadioButton opcionSaleDeLaApp_XRb;
    ArrayAdapter<String> consultaCuentasOrdenAscendente_ArrayAdapter;
    //CheckBox limpiarBuscar_XChB;
    String copiarBuscar_String;

    /*
    //Abrir la bd en lectura
    A1_AyudanteBD a1_ayudanteBD;
    private SQLiteDatabase db;
    @Override
    public void onStart() {
        super.onStart();
        // Abrimos la base de datos cuando empieza la operación
        db = a1_ayudanteBD.getReadableDatabase();
    }*/

    SQLiteDatabase db;
    A1_1_AyudanteBD ayudante_Class;

    D_F3_1_AdaptadorTransaccionesInformes sumaPorCuenta_AdaptadorTransaccionesInformes_Class;
    public F3_1_VerInformePrincipal() {
        sumaPorCuenta_AdaptadorTransaccionesInformes_Class = null;
    }

    Button calculadoraLibre_XBt;

    // Badge numérico (tipo WhatsApp) sobre el botón ✔️ de Auditoría de
    // Clasificación — ver actualizarBadgeAuditoria().
    private TextView auditoriaClasificacionBadge_XTv;

    //Seccion 2 onCreateView
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View inflarViews_View = inflater.inflate(R.layout.f3_2_informes_adaptador_transacciones,container,false);

        calculadora_Fragment = new F6_Calculadora();
        calculadoraLibre_XBt = inflarViews_View.findViewById(R.id.calculadoraLibre_XBt);

        // Abrimos la base de datos cuando empieza la operación
        if (ayudante_Class != null) {
            ayudante_Class = new A1_1_AyudanteBD(getActivity(), balanceSqlite_String_PSF, null,  version1BalanceSqlite_int_PSF);
            db = ayudante_Class.getReadableDatabase();
        } else {
        }


        inflarViews_View.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //Vacio para que no se activen los fragments de la lista
            }
        });

        //Casting

        envolventeEncabezado_XLl = (LinearLayout)inflarViews_View.findViewById(R.id.envolventeEncabezado_XLl);
        todasLasTransacciones_XLv = (ListView) inflarViews_View.findViewById(R.id.todasLasTransacciones_XLv);
        resumenLiquidez_XTv = (TextView) inflarViews_View.findViewById(R.id.resumenLiquidez_XTv); // ⭐ 31-oct
        // ⭐ NUEVO (31-oct): al tocar el resumen se abre su composición (liquidez → tipo → cuenta).
        resumenLiquidez_XTv.setOnClickListener(v ->
                new A1BASES.A15_DesgloseLiquidezDialogo().mostrar(getActivity()));
        //limpiarBuscar_XChB = (CheckBox) inflarViews_View.findViewById(R.id.limpiarBuscar_XChB);
        //Casting otros fragments
        consultaPorCuentaYFechaEnOtroFragment_XSp = (Spinner)inflarViews_View.findViewById(R.id.consultaPorCuentaYFechaEnOtroFragment_XSp);
        configurarListaCuentasConsulta(inflarViews_View); // ⭐ (15-nov) ▾
        calculadora_Fragment = new F6_Calculadora();
        valorRecibidoResultadoCalculadora_XTv = (TextView) inflarViews_View.findViewById(R.id.valorRecibidoResultadoCalculadora_XTv);
        opcionSaleDeLaApp_XRb = (RadioButton) inflarViews_View.findViewById(R.id.opcionSaleDeLaApp_XRb);

        //Variables e instancias

        ayudanteBD_Class = new A1_1_AyudanteBD(getActivity(),balanceSqlite_String_PSF,null,version1BalanceSqlite_int_PSF);
        //consultasClass = new A2ConsultasAnterior(getActivity());
        a22QueryManager = new A22_QueryManager(getActivity());

        sqLiteDatabase_Abstracta = ayudanteBD_Class.getReadableDatabase();

        envolventeEncabezado_XLl.setVisibility(View.VISIBLE);
        verTransaccionesPorCuentaConSpinner();
        dynamicCrudUpdate();
        listenerOtrosFragments();
        todasLasTransacciones_XLv.setAdapter(sumaPorCuenta_AdaptadorTransaccionesInformes_Class);

        buscar_XTv = inflarViews_View.findViewById(R.id.buscar_XTv);
        buscar_XTv.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

                sumaPorCuenta_AdaptadorTransaccionesInformes_Class.filtrarPorTextoExcrito(buscar_XTv.getText().toString());
                // ⭐ (15-nov, Jorge): si hay una consulta de cuenta abierta (▾ o una fila), se cierra
                // al escribir para que se vea el informe filtrado.
                cerrarConsultaDeCuenta();

            }
            @Override
            public void afterTextChanged(Editable s) {

            }
        });

        /*limpiarBuscar_XChB.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (limpiarBuscar_XChB.isChecked()){
                    copiarBuscar_String = buscar_XTv.getText().toString();
                    buscar_XTv.setText("");
                    buscar_XTv.setBackgroundColor(Color.parseColor("#F4D7F5"));
                    limpiarBuscar_XChB.setChecked(true);
                    limpiarBuscar_XChB.setText("+");

                    // ✅ CERRAR/REMOVER F32
                    Fragment f32 = getActivity().getSupportFragmentManager().findFragmentByTag("F32_TAG");
                    if (f32 != null) {
                        getActivity().getSupportFragmentManager().beginTransaction()
                                .remove(f32)
                                .commit();
                    }
                }
                else if (!limpiarBuscar_XChB.isChecked()) {
                    buscar_XTv.setText(copiarBuscar_String);
                    buscar_XTv.setBackgroundColor(Color.parseColor("#1de9b6"));
                    limpiarBuscar_XChB.setChecked(false);
                    limpiarBuscar_XChB.setText("-");

                }
            }
        });*/

        cleanPasteQueryAccount_XChB = (Button) inflarViews_View.findViewById(R.id.cleanPasteQueryAccount_XChB);

        // ⭐ REDISEÑO (11-nov, Jorge): el ↻ de "Texto a buscar" usa el mismo ciclo que F1
        // (A18_CicloCampo): lleno → vacío → lo borrado → consulta anterior, con memoria propia
        // guardada en preferencias. El filtro del informe lo aplica el TextWatcher de buscar_XTv
        // al poner o quitar el texto, así que no hace falta lanzar nada más aquí.
        final A1BASES.A18_CicloCampo cicloBuscar = new A1BASES.A18_CicloCampo(
                requireContext(), "f3_1_buscar", buscar_XTv, null);
        cleanPasteQueryAccount_XChB.setOnClickListener(v -> cicloBuscar.tocar());
        cleanPasteQueryAccount_XChB.setOnLongClickListener(v -> cicloBuscar.tocarLargo());

        if (calculadoraLibre_XBt != null) {
            calculadoraLibre_XBt.setOnClickListener(v -> mostrarCalculadoraLibre());
        }

        Button auditoriaClasificacion_XBt = inflarViews_View.findViewById(R.id.auditoriaClasificacion_XBt);
        if (auditoriaClasificacion_XBt != null) {
            auditoriaClasificacion_XBt.setOnClickListener(v -> mostrarAuditoriaClasificacion());
        }
        auditoriaClasificacionBadge_XTv = inflarViews_View.findViewById(R.id.auditoriaClasificacionBadge_XTv);
        actualizarBadgeAuditoria();

        return inflarViews_View;

    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresca el badge del botón ✔️ cada vez que se vuelve a esta
        // pantalla — por ejemplo al regresar de corregir un documento en
        // F1_CrudDocumento (ver F1_CrudDocumento.actualizarBadgeAuditoria()
        // para el mismo badge en esa otra pantalla).
        actualizarBadgeAuditoria();
        // ⭐ (1-ene-2027, Jorge) se vuelve de editar un documento: reabrir la consulta de la cuenta
        if (A1BASES.A52_VolverInformes.pendienteConsulta != null && getView() != null) {
            final String c = A1BASES.A52_VolverInformes.pendienteConsulta;
            A1BASES.A52_VolverInformes.pendienteConsulta = null;
            getView().post(() -> { if (isAdded()) abrirTransaccionesDeCuenta(c); });
        }
        A1BASES.A42_Vencimientos.actualizarIndicador(getActivity()); // ⭐ (10-dic, Jorge) ⏰ también en Informes
        A1BASES.A46_IndicadorConciliacion.actualizar(getActivity()); // ⭐ (8-dic, Jorge) ⚖ conciliación
    }

    @Override
    public void onPause() {
        super.onPause();
        A1BASES.A42_Vencimientos.ocultarIndicador(getActivity()); // ⭐ (10-dic) ⏰ solo sobre Informes
        A1BASES.A46_IndicadorConciliacion.ocultar(getActivity()); // ⭐ (8-dic) solo sobre Informes
    }

    /**
     * Actualiza el badge numérico (tipo WhatsApp) del botón ✔️ de Auditoría
     * de Clasificación con la cantidad actual de transacciones desalineadas.
     * Crea su propia instancia de A22_QueryManager, igual que hace
     * A11_AuditoriaClasificacionDialogo, para no depender del orden de
     * inicialización del campo a22QueryManager de este fragment.
     */
    private void actualizarBadgeAuditoria() {
        if (auditoriaClasificacionBadge_XTv == null || getContext() == null) return;
        int cantidad = new A22_QueryManager(getContext())
                .queryTransaccionesDesalineadas().size();
        A99_MetodosVarios.actualizarBadgeNumerico(auditoriaClasificacionBadge_XTv, cantidad);
    }

    // ⭐ NUEVO (31-oct, pedido de Jorge): resumen de saldos por nivel de liquidez.
    TextView resumenLiquidez_XTv;

    private void mostrarResumenLiquidez() {
        if (resumenLiquidez_XTv == null) return;
        A1BASES.A1_1_AyudanteBD ayudante = new A1BASES.A1_1_AyudanteBD(getActivity(), "balance.db",
                null, A1BASES.A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        android.database.sqlite.SQLiteDatabase db = ayudante.getReadableDatabase();
        try {
            java.util.LinkedHashMap<String, Long> totales =
                    A1BASES.A1_1_AyudanteBD.sumarSaldosPorLiquidez(db);
            A1BASES.A54_Dinero.Formato formato = new A1BASES.A54_Dinero.Formato(); // ⭐ v48
            // ⭐ (12-nov): la moneda configurada (F2 › 4) junto al título del resumen.
            StringBuilder texto = new StringBuilder("Liquidez en "
                    + A1BASES.A1_1_AyudanteBD.monedaConfigurada(db) + " — ");
            boolean primero = true;
            for (java.util.Map.Entry<String, Long> e : totales.entrySet()) {
                if (!primero) texto.append("  ·  ");
                texto.append(e.getKey()).append(": $").append(formato.format(e.getValue()));
                primero = false;
            }
            texto.append("   ▸ ver composición");
            resumenLiquidez_XTv.setText(texto.toString());
        } catch (Exception e) {
            resumenLiquidez_XTv.setText("");
            android.util.Log.e("F3_1", "No se pudo calcular el resumen de liquidez: " + e.getMessage());
        } finally {
            db.close();
        }
    }

    // ⭐ NUEVO (31-oct, pedido de Jorge): recibe las cuentas YA ordenadas como balance
    // (clase → clasificación → tipo → cuenta, ver A21_OptimizedQuery.obtenerSumaNetoCuentaPorCuenta)
    // y devuelve la misma lista con filas de subtotal intercaladas al cerrar cada grupo:
    // nivel 1 por tipo de cuenta, nivel 2 por clasificación, nivel 3 total por clase.
    // Las cuentas sin tipo forman su propio grupo "Sin tipo de cuenta" al final.
    // ⭐ CAMBIO (31-oct, 2da ronda con Jorge): cada grupo queda delimitado — arriba un
    // SUBTÍTULO con su nombre (sin la palabra "Total") justo antes de su primera cuenta, y abajo
    // su fila de Total. Mismos niveles y misma regla para omitir nombres repetidos en ambos.
    private ArrayList<A3_2_TipoTransaccionesGetsYSets> intercalarSubtotales(
            ArrayList<A3_2_TipoTransaccionesGetsYSets> cuentas) {
        ArrayList<A3_2_TipoTransaccionesGetsYSets> resultado = new ArrayList<>();
        String claseActual = null, clasificacionActual = null, tipoActual = null;
        long sumaTipo = 0, sumaClasificacion = 0, sumaClase = 0;
        boolean hayGrupo = false;

        for (A3_2_TipoTransaccionesGetsYSets item : cuentas) {
            String clase = item.tipoT_18ClaseNombre_String != null
                    ? item.tipoT_18ClaseNombre_String : "Sin tipo de cuenta";
            String clasificacion = item.tipoT_19ClasificacionNombre_String != null
                    ? item.tipoT_19ClasificacionNombre_String : clase;
            String tipo = item.tipoTget_17TipoCuentaNombreMetodoEnA5() != null
                    ? item.tipoTget_17TipoCuentaNombreMetodoEnA5() : clase;

            boolean abreClase = true, abreClasificacion = true, abreTipo = true;
            if (hayGrupo) {
                abreClase = !clase.equals(claseActual);
                abreClasificacion = abreClase || !clasificacion.equals(clasificacionActual);
                abreTipo = abreClasificacion || !tipo.equals(tipoActual);
                // Cierre (límite inferior) de los grupos que terminan.
                if (abreTipo) {
                    resultado.add(filaSubtotal(1, "Total " + tipoActual, sumaTipo));
                    sumaTipo = 0;
                }
                if (abreClasificacion && !clasificacionActual.equals(tipoActual)) {
                    resultado.add(filaSubtotal(2, "Total " + clasificacionActual, sumaClasificacion));
                }
                if (abreClasificacion) sumaClasificacion = 0;
                if (abreClase && !claseActual.equals(clasificacionActual)) {
                    resultado.add(filaSubtotal(3, "TOTAL " + claseActual.toUpperCase(), sumaClase));
                }
                if (abreClase) sumaClase = 0;
            }
            // Apertura (límite superior) de los grupos que empiezan: subtítulos.
            if (abreClase && !clase.equals(clasificacion)) {
                resultado.add(filaEncabezado(3, clase.toUpperCase()));
            }
            if (abreClasificacion && !clasificacion.equals(tipo)) {
                resultado.add(filaEncabezado(2, clasificacion));
            }
            if (abreTipo) {
                resultado.add(filaEncabezado(1, tipo));
            }

            resultado.add(item);
            long valor = item.tipoTget_5ValorMetodoEnA5();
            sumaTipo += valor;
            sumaClasificacion += valor;
            sumaClase += valor;
            claseActual = clase;
            clasificacionActual = clasificacion;
            tipoActual = tipo;
            hayGrupo = true;
        }

        if (hayGrupo) {
            resultado.add(filaSubtotal(1, "Total " + tipoActual, sumaTipo));
            if (!clasificacionActual.equals(tipoActual)) {
                resultado.add(filaSubtotal(2, "Total " + clasificacionActual, sumaClasificacion));
            }
            if (!claseActual.equals(clasificacionActual)) {
                resultado.add(filaSubtotal(3, "TOTAL " + claseActual.toUpperCase(), sumaClase));
            }
        }
        return resultado;
    }

    private A3_2_TipoTransaccionesGetsYSets filaEncabezado(int nivel, String titulo) {
        A3_2_TipoTransaccionesGetsYSets fila =
                new A3_2_TipoTransaccionesGetsYSets(titulo, "", 0, "", "");
        fila.nivelSubtotal = nivel;
        fila.esEncabezadoGrupo = true;
        return fila;
    }

    private A3_2_TipoTransaccionesGetsYSets filaSubtotal(int nivel, String titulo, long suma) {
        A3_2_TipoTransaccionesGetsYSets fila =
                new A3_2_TipoTransaccionesGetsYSets(titulo, "", (int) suma, "", "");
        fila.nivelSubtotal = nivel;
        return fila;
    }

    public void dynamicCrudUpdate() {
        mostrarResumenLiquidez();
        ArrayList<A3_2_TipoTransaccionesGetsYSets> resultadoCompleto =
                a22QueryManager.queryNetSumTransactionsAccountByAccount();

        // Filtrar valores distintos de cero
        ArrayList<A3_2_TipoTransaccionesGetsYSets> resultadoFiltrado = new ArrayList<>();
        for (A3_2_TipoTransaccionesGetsYSets item : resultadoCompleto) {
            // Usar el getter correcto: tipoTget_5ValorMetodoEnA5()
            if (item.tipoTget_5ValorMetodoEnA5() != 0) {
                resultadoFiltrado.add(item);
            }
        }

        // ⭐ NUEVO (31-oct, pedido de Jorge): balance general clasificado — se intercalan filas
        // de subtotal por tipo de cuenta, por clasificación y total por clase.
        resultadoFiltrado = intercalarSubtotales(resultadoFiltrado);

        sumaPorCuenta_AdaptadorTransaccionesInformes_Class =
                new D_F3_1_AdaptadorTransaccionesInformes(getActivity(), resultadoFiltrado);
        todasLasTransacciones_XLv.setAdapter(sumaPorCuenta_AdaptadorTransaccionesInformes_Class);

        A23_QueryResult queryAzAllAccounts_Result = a22QueryManager.queryAzAllAccounts();
        ArrayList<String> queryAzAllAccounts_Result_ArrayLS = queryAzAllAccounts_Result.getDatos();
        consultaCuentasOrdenAscendente_ArrayAdapter = new ArrayAdapter<String>(getActivity(),
                android.R.layout.simple_list_item_multiple_choice,
                queryAzAllAccounts_Result_ArrayLS);
        consultaCuentasOrdenAscendente_ArrayAdapter.notifyDataSetChanged();
        consultaPorCuentaYFechaEnOtroFragment_XSp.setAdapter(consultaCuentasOrdenAscendente_ArrayAdapter);

    }

    public void listenerOtrosFragments () {
         dynamicCrudUpdate();

         //foco 2 listener spiner
        //Eventos
        consultaPorCuentaYFechaEnOtroFragment_XSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int i, long l) {

                if(consultaPorCuentaYFechaEnOtroFragment_XSp.getSelectedItem().toString().isEmpty()){
                    return;
                }
                else{
                    verTransaccionesPorCuentaConSpinnerEnF2();
                    consultaPorCuentaYFechaEnOtroFragment_XSp.setSelection(0);
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {

            }
        });

        opcionSaleDeLaApp_XRb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {


                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle("¿Salir de la App ?")
                        //.setTitle("Sale")
                        .setCancelable(false)
                        .setPositiveButton("Si",
                                new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int id) {
                                        android.os.Process.killProcess(android.os.Process.myPid()); //Su funcion es algo similar a lo que se llama
                                    }
                                }
                        )
                        .setNegativeButton("Continuar",
                                new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int id) {
                                    }
                                }
                        );
                AlertDialog alert = builder.create();
                alert.show();

            }
        });

    }
    /**
     * ⭐ NUEVO (15-nov, Jorge): ▾ junto a "Texto a buscar" abre la lista completa de cuentas y
     * abre las transacciones de la elegida en un paso (atajo; el campo sigue filtrando el
     * informe). Reemplaza al spinner, que queda oculto; abre F3_2 igual que tocar una fila.
     */
    private void configurarListaCuentasConsulta(View raiz) {
        View boton = raiz.findViewById(R.id.listaCuentasConsulta_XBt);
        if (boton == null) return;
        boton.setOnClickListener(v -> {
            if (getActivity() == null || consultaCuentasOrdenAscendente_ArrayAdapter == null) return;
            java.util.List<String> cuentas = new java.util.ArrayList<>();
            for (int k = 0; k < consultaCuentasOrdenAscendente_ArrayAdapter.getCount(); k++) {
                String c = String.valueOf(consultaCuentasOrdenAscendente_ArrayAdapter.getItem(k));
                if (!c.trim().isEmpty()) cuentas.add(c);
            }
            if (cuentas.isEmpty()) return;
            A1BASES.A26_Teclado.ocultar(getActivity());
            new androidx.appcompat.app.AlertDialog.Builder(getActivity())
                    .setTitle("Consultar cuenta (" + cuentas.size() + ")")
                    .setItems(cuentas.toArray(new String[0]), (d, i) -> abrirTransaccionesDeCuenta(cuentas.get(i)))
                    .setNegativeButton("Cerrar", null)
                    .show();
        });
    }

    private void cerrarConsultaDeCuenta() {
        if (getActivity() == null || !isAdded()) return;
        Fragment f32 = getActivity().getSupportFragmentManager().findFragmentByTag("F32_TAG");
        if (f32 != null && f32.isAdded()) {
            getActivity().getSupportFragmentManager().beginTransaction().remove(f32).commitAllowingStateLoss();
        }
    }

    private void abrirTransaccionesDeCuenta(String cuenta) {
        try {
            Fragment fragment = new F3_2_VerItemTransaccion();
            Bundle bundle = new Bundle();
            bundle.putString("keyAccount", cuenta);
            bundle.putBoolean("origenInformes", true); // ⭐ (1-ene-2027) para volver a Informes
            fragment.setArguments(bundle);
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.contenedor_fragments_f0_Xf, fragment, "F32_TAG")
                    .commit();
        } catch (Exception e) {
            A1BASES.A47_Aviso.makeText(getActivity(), "No se puede ver la vista", Toast.LENGTH_SHORT).show();
        }
    }

//foco 1 metodo spiner
    public void verTransaccionesPorCuentaConSpinnerEnF2 () {
        try {
            String accountToQuery = consultaPorCuentaYFechaEnOtroFragment_XSp.getSelectedItem().toString();
            Fragment fragment = new F3_2_VerItemTransaccion();
            Bundle bundle = new Bundle();
            bundle.putString("keyAccount", accountToQuery);
            bundle.putBoolean("origenInformes", true); // ⭐ (1-ene-2027) para volver a Informes
            fragment.setArguments(bundle);
            getActivity().getSupportFragmentManager().beginTransaction().replace(R.id.contenedor_fragments_f0_Xf,
                    fragment).commit();
        }
        catch (Exception e) {
            A1BASES.A47_Aviso.makeText(getActivity(), "Error no se puede ver la vista", Toast.LENGTH_SHORT).show();
        }
    }


    //Seccion 3

    //Metodos

    public void verTransaccionesPorCuentaConSpinner() {

//foco 3 item click listview
        todasLasTransacciones_XLv.setOnItemClickListener(new AdapterView.OnItemClickListener() {

            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {

                try {
                    // ⭐ NUEVO (31-oct): las filas de subtotal no son cuentas — no se abren.
                    Object filaTocada = parent.getItemAtPosition(position);
                    if (filaTocada instanceof A3_2_TipoTransaccionesGetsYSets
                            && ((A3_2_TipoTransaccionesGetsYSets) filaTocada).esFilaSubtotal()) {
                        return;
                    }

                    String c3_Cuenta_String = ((TextView) view.findViewById(R.id.c3_Cuenta_XTv)).getText().toString();

                    Fragment fragment = new F3_2_VerItemTransaccion();
                    Bundle bundle = new Bundle();
                    bundle.putString("keyAccount", c3_Cuenta_String);
            bundle.putBoolean("origenInformes", true); // ⭐ (1-ene-2027) para volver a Informes

                    fragment.setArguments(bundle);
                    getActivity().getSupportFragmentManager().beginTransaction()
                            .replace(R.id.contenedor_fragments_f0_Xf, fragment, "F32_TAG") // ✅ AGREGAR TAG AQUÍ
                            .commit();

                } catch (Exception e) {

                    A1BASES.A47_Aviso.makeText(getActivity(), "No se puede ver la vista", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    //Cerrar la bd
    @Override
    public void onStop() {
        super.onStop();
        // Cerramos la base de datos cuando se detiene el fragment
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    private void mostrarCalculadoraLibre() {
        if (getFragmentManager() == null) return;

        // Usar factory method sin callback
        F6_Calculadora calculadora = F6_Calculadora.newInstanceLibre();
        calculadora.show(getFragmentManager(), "calculadora_libre");
    }

    private void mostrarAuditoriaClasificacion() {
        if (getFragmentManager() == null) return;

        A11_AuditoriaClasificacionDialogo.newInstance()
                .show(getFragmentManager(), "auditoria_clasificacion");
    }

}