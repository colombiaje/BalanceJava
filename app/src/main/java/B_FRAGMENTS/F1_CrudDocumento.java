package B_FRAGMENTS;

import static A1BASES.A1_1_AyudanteBD.balanceSqlite_String_PSF;
import static A1BASES.A1_1_AyudanteBD.version1BalanceSqlite_int_PSF;
import static A1BASES.A9_2_BackupFile.BALANCE_FOLDER;

import android.Manifest;
import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.gridlayout.widget.GridLayout;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.jj.appbalancev31.R;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import A1BASES.A10_3_ValidadorProrrateable;
import A1BASES.A11_AuditoriaClasificacionDialogo;
import A1BASES.A1_1_AyudanteBD;
import A1BASES.A1_2_OperacionesBD;
import A1BASES.A3_2_TipoTransaccionesGetsYSets;
import A1BASES.A5_CacheManager;
import A1BASES.A6_3_CSVDriveUploader;
import A1BASES.A8_CalculadoraCallback;
import A1BASES.A99_MetodosVarios;
import A1BASES.A9_VisorTablasDialogo;
import A2QueryBD.A22_QueryManager;
import A2QueryBD.A23_QueryResult;
import B1_F1Support.B11_DocumentCalculator;
import B1_F1Support.B12_DocumentPersistence;
import B1_F1Support.B13_NavigationManager;
import B1_F1Support.B14_UIStateController;
import B1_F1Support.inflateunits.CalendarioUnit;
import B1_F1Support.inflateunits.ControlAccountsUnit;
import B1_F1Support.inflateunits.CreateNewUnit;
import B1_F1Support.inflateunits.CreateTemplateUnit;
import B1_F1Support.inflateunits.CrudOptionsUnit;
import B1_F1Support.inflateunits.ExecuteButtonsUnit;
import B1_F1Support.inflateunits.RecordDocumentUnit;
import B1_F1Support.inflateunits.SeeDocumentUnit;
import B1_F1Support.inflateunits.UpdateDeleteUnit;
import D_ADAPTERS.D_F1_AdaptadorCrudDocumento;

public class F1_CrudDocumento extends DialogFragment implements A8_CalculadoraCallback {

    // =========================================================
    // SECTION 1 — Fragment state flags
    // Controls lifecycle, restoration and navigation behavior
    // =========================================================
    public boolean estaRestaurando          = false;
    // ⭐ NUEVO (29-oct): true mientras restoreBackups() restaura la cuenta de conciliación
    // (cuentaConciliacion_XSp) desde la caché — ver el comentario junto a su uso en
    // restoreBackups() y en RecordDocumentUnit.setupConciliacionSpinner().
    public boolean restaurandoConciliacion   = false;
    private boolean esReanudacionDeSistema   = false;
    public boolean vieneDeVerItemTransaccion = false;
    private boolean saliendoHaciaF2          = false;
    // true desde que se crea una instancia nueva de F1 para recibir el documento de F3_2 hasta
    // que recibirBundleDeVerItemTransaction() termina. Mientras tanto la pantalla está en blanco
    // y su onPause NO debe tratarla como "área vacía" (borraría los registros del slot 3).
    private boolean bundleF3_2Pendiente      = false;
    public boolean vieneDeNavController = false;
    public boolean vieneDeHome          = false;
    public int     areaGuardadaCanalA   = 0;
    public int     currentRadioButtonId;

    // Item puntual a abrir automáticamente (detalle) apenas termine de
    // cargarse el documento por Canal D — usado desde
    // A11_AuditoriaClasificacionDialogo (cargarDocumentoDesdeAuditoria) para
    // aterrizar directo en el registro con el error, no solo en el
    // documento. Se consume una sola vez (ver abrirItemPendienteDeAuditoriaSiExiste()).
    private String itemPendienteDeAuditoria_String;

    // Badge numérico (tipo WhatsApp) sobre el botón ✔️ de Auditoría de
    // Clasificación — ver actualizarBadgeAuditoria().
    private TextView auditoriaClasificacionBadge_XTv;

    // Badge numérico (tipo WhatsApp) sobre el botón 💾 de caché — ver
    // actualizarBadgeCache().
    private TextView cacheBackupBadge_XTv;

    // =========================================================
    // SECTION 2 — UI state flags
    // Controls modes, dialogs and copy/paste behavior
    // =========================================================
    public boolean enModoModificacion            = false;
    // ⭐ (14-nov): true solo cuando el usuario eligió la cuenta (autocomplete o ↻); así el
    // signo se abre solo en ese caso y no al restaurar la caché.
    public boolean abrirSignoTrasCuenta          = false;
    private boolean ascending_Boolean             = true;
    public boolean isCopyMode                    = true;
    private String  cuentaOriginalEnModificacion  = "";
    public String  copiedText                    = "";

    // =========================================================
    // SECTION 3 — Canal D state
    // Swap button slot 3 ↔ slot 4 and its snackbar control
    // =========================================================
    public Button  botonVerde_XBt          = null;
    public boolean snackbarVerdeYaMostrado = false;

    // =========================================================
    // SECTION 4 — Class instances (helpers and DB)
    // =========================================================
    public A1_1_AyudanteBD                ayudante_Class;
    public A99_MetodosVarios              metodosVarios_Class;
    public A1_2_OperacionesBD             a2operacionesBD;
    private A6_3_CSVDriveUploader          csvDriveUploader;
    private F6_Calculadora                 calculadora_Fragment;
    public A22_QueryManager a22QueryManager;
    private SQLiteDatabase                 db;
    private SQLiteDatabase                 sqliteDatabase_Abstracta;
    public B11_DocumentCalculator calculator;
    B11_DocumentCalculator.Sumas sumasActuales = new B11_DocumentCalculator.Sumas();
    B14_UIStateController uiState;

    public B13_NavigationManager navManager;

    public B12_DocumentPersistence persistence;

    // =========================================================
    // SECTION 5 — Query results (data from DB)
    // =========================================================
    private A23_QueryResult<String> resultadoCuentasOrdenAZ;
    private List<String>                                   cuentasConciliablesAZ_List;
    public List<String>                                   accountAllAz_List;
    private List<String>                                   documentosAz_Lista_Resultado;
    public List<A3_2_TipoTransaccionesGetsYSets>          transaccionesUnDocumento_ArrayListTT_Result;
    public String                                         documentoRecibido_Resultado_String;
    public String[]                                       atributosCuenta_ArrayS;
    public HashMap<String, Integer>                       movimientosOriginalesDocumento_HashMap = new HashMap<>();
    public boolean                                        documentoCargadoParaEdicion = false;
    private String                                         documentoEnEdicion_ID       = "";

    // =========================================================
    // SECTION 6 — Document list (items and adapters)
    // =========================================================
    public ArrayList<A3_2_TipoTransaccionesGetsYSets> listaDocumento_ArrayLTT      = new ArrayList<>();
    ArrayList<A3_2_TipoTransaccionesGetsYSets> itemsListaBackup_ArrayListTipoT;
    ArrayList        cuentasConciliablesDeItemsLista_ArrayList                = new ArrayList<String>();
    public D_F1_AdaptadorCrudDocumento conexionListDocumentForGeneralWithListView_Adaptador1_TipoT;
    public ArrayAdapter<String> adapterConsecutivoDocAz;
    ArrayAdapter<String> consultacuentasOrdenAscendente_List_ArrayAdapter;
    ArrayAdapter         adaptadorCuentasConciliables;
    ArrayAdapter         adaptadorCuentaVaciaParaIniciar_ArrayAdapter;
    public List                 signos_ListString;

    // =========================================================
    // SECTION 7 — Calculation variables (financial totals)
    // Prefix $ = monetary accumulator
    // =========================================================
    public Integer $sAc = 0;
    public Integer $dAc = 0;
    public Integer $valorAc = 0;
    public Integer $mTP;
    public Integer $mTN;
    public Integer $mCP;
    public Integer $mCN;
    public Integer $netoT;
    public Integer $netoMC;
    Integer $netoMTSinMC;
    Integer $netoTSinCaja;
    public Integer $quedaPorRegistrar = 0;
    public Integer $quedaPorRegistrarConRegistroActual = 0;
    public Integer $adicionesAc;
    public Integer $diferenciaAConciliar_Integer              = 0;
    public int         sumaTransaccionesCuenta2;

    // =========================================================
    // SECTION 8 — Date variables
    // =========================================================
    public static Integer[] dateCurrent_ArrayInteger;
    public Integer DateOfDocument_Integer          = 0;
    public Integer otherDateAssignedInCreateNew_Int;
    public int     dateTemplateAssignedInCaledarView_Int;
    public int     dateInUpdateAssignedInCaledarView_Int;
    Date    fechaInicialEnAdicionar_Date;
    String  fechaFormateada_String;
    String  fechayHoraTransacciones_String;

    // =========================================================
    // SECTION 9 — String working variables
    // =========================================================
    public static String documentoABuscarRecibido;
    public static String        consecutivoRegistroAModificar_StringStatic = null;
    String nombreIdrB;
    public String docABuscar_String;
    String cuentaRegistroInicial_String;
    String cuentaConciliableASumar;
    String cuentaConciliableASumar2;
    public String descripcionPLantillaABuscar_String;
    String descripcionABuscarEnPlantilla_String;
    String leeDocODescricionRecibido_String;
    public String nuevoNumeroDocEnAdicionar_String;
    String estadoChBOtraFechaInicialEnAdicionar_String;
    public String copiarValorAnterior_String;
    public String copiarSigno_String;
    public String copiarDesripcionAnterior_String;
    public String copiarCuentaSpinnerAnterior_String;
    /** ⭐ (11-nov) Lo que se borró con el ↻ de cada campo del registro, por id del campo. */
    public final java.util.Map<Integer, String> borradoPorCampo = new java.util.HashMap<>();
    /** ⭐ (11-nov) Texto que el ciclo del ↻ dejó en cada campo (para saber si el usuario escribió encima). */
    public final java.util.Map<Integer, String> textoCicloPorCampo = new java.util.HashMap<>();

    // ⭐ NUEVO (11-nov, Jorge): la memoria del ↻ (registro anterior, lo borrado y el paso del
    // ciclo de cada campo) se guarda en las preferencias, para que siga disponible al volver a
    // la app (botón de inicio, rotación, la app cerrada por el sistema) y el usuario pueda seguir
    // con el registro a medio llenar que recupera la caché.
    private static final String PREF_MEMORIA = "MemoriaRegistroF1";

    private String nombreCampoMemoria(int id) {
        if (id == R.id.valor_XEt) return "valor";
        if (id == R.id.descripcion_XAtv) return "descripcion";
        if (id == R.id.cuenta_XAtv) return "cuenta";
        return null;
    }

    public void guardarMemoriaRegistro() {
        if (getContext() == null) return;
        android.content.SharedPreferences.Editor ed = getContext()
                .getSharedPreferences(PREF_MEMORIA, android.content.Context.MODE_PRIVATE).edit();
        ed.clear();
        ed.putString("anterior_valor", copiarValorAnterior_String);
        ed.putString("anterior_descripcion", copiarDesripcionAnterior_String);
        ed.putString("anterior_cuenta", copiarCuentaSpinnerAnterior_String);
        for (java.util.Map.Entry<Integer, String> e : borradoPorCampo.entrySet()) {
            String n = nombreCampoMemoria(e.getKey());
            if (n != null) ed.putString("borrado_" + n, e.getValue());
        }
        for (java.util.Map.Entry<Integer, String> e : textoCicloPorCampo.entrySet()) {
            String n = nombreCampoMemoria(e.getKey());
            if (n != null) ed.putString("ciclo_" + n, e.getValue());
        }
        ed.apply();
    }

    public void cargarMemoriaRegistro() {
        if (getContext() == null) return;
        android.content.SharedPreferences sp = getContext()
                .getSharedPreferences(PREF_MEMORIA, android.content.Context.MODE_PRIVATE);
        copiarValorAnterior_String = sp.getString("anterior_valor", copiarValorAnterior_String);
        copiarDesripcionAnterior_String = sp.getString("anterior_descripcion", copiarDesripcionAnterior_String);
        copiarCuentaSpinnerAnterior_String = sp.getString("anterior_cuenta", copiarCuentaSpinnerAnterior_String);
        int[] ids = {R.id.valor_XEt, R.id.descripcion_XAtv, R.id.cuenta_XAtv};
        for (int id : ids) {
            String n = nombreCampoMemoria(id);
            String b = sp.getString("borrado_" + n, null);
            String c = sp.getString("ciclo_" + n, null);
            if (b != null) borradoPorCampo.put(id, b);
            if (c != null) textoCicloPorCampo.put(id, c);
        }
    }
    public String ultimoDocumentoEnLaTabla;
    public String[] cuentaDemasRegistros_ArrayS;
    public String[] signosAlRegistrar_ArrayString;

    // =========================================================
    // SECTION 10 — Views: layout areas (GridLayout / LinearLayout)
    // =========================================================
    public GridLayout  crudOptionsArea_XGl;
    public GridLayout  areaCreateNew_XGl;
    public GridLayout  areaTemplate_XGl;
    public GridLayout  areaUpdateAndDelete_XGl;
    public GridLayout  areaConciliacion_XGl;
    public GridLayout  areaConciliacionYRegistro_XGl;
    public GridLayout  areaCalendario_XGl;
    public GridLayout  areaDocumento_XGl;
    public GridLayout  seccion1HaceRegistrosItemsLista_XGl;
    public GridLayout  cuenta_XGL;
    public GridLayout  transacciones_crud_XCL;
    public LinearLayout areaButtons_XLL;
    public LinearLayout envolventeEncabezadoItemLista_XLl;
    public ListView    listaDocumento_XLv;
    public CalendarView calendarView_XCv;

    // =========================================================
    // SECTION 11 — Views: RadioGroup and RadioButtons
    // =========================================================
    public RadioGroup optionsDoc_XRg;
    public RadioButton create_XRb;
    public RadioButton template_XRb;
    public RadioButton updateDelete_XRb;

    // =========================================================
    // SECTION 12 — Views: Spinners
    // =========================================================
    public Spinner signo_XSp;
    public Spinner cuenta_XSp;
    public Spinner cuentaConciliacion_XSp;
    public Spinner consultaPorCuentaYFechaEnOtroFragment_XSp;

    // =========================================================
    // SECTION 13 — Views: AutoCompleteTextView
    // =========================================================
    public AutoCompleteTextView descripcion_XAtv;
    public AutoCompleteTextView cuenta_XAtv;
    public AutoCompleteTextView         descripcionABuscarEnPlantilla_XAtv;
    public AutoCompleteTextView         buscarCuentaParaTransaccionest_XAT;
    public AutoCompleteTextView  documentoABuscarParaEditar_XATv;

    // =========================================================
    // SECTION 14 — Views: EditText
    // =========================================================
    public EditText valor_XEt;
    public EditText inputPhysicalVsAccounting_XEt;
    EditText campoActivo;

    // =========================================================
    // SECTION 15 — Views: TextView
    // =========================================================
    public TextView valorRecibidoResultadoCalculadora_XTv;
    TextView contenidoCalculadora_XTv;
    public TextView numeroConsecutivoDoc_XTv;
    public TextView consecutivoItemRegistro_XTv;
    public TextView controlACeroTotales_XTv;
    public TextView sumaPositivos_XTv;
    public TextView sumaNegativos_XTv;
    public TextView dateInCreateNew_XTv;
    public TextView otherDateInCreateNew_XTv;
    public TextView dateInTemplate_XTv;
    public TextView consecutivoNuevoDocEnPLantilla_XTv;
    public TextView documentoYFechaInicialBaseDeLaPLantilla_XTv;
    public TextView diferenciaAConciliar_XTv;
    public TextView saldoCuentaAconciliar_XTv;
    public TextView dateInUpdate_XTv;
    public TextView changeOfDateInUpdate_XTv;
    // NOTE: EtiquetaFechaNueva_XTv and etiquetadateInUpdate_XTv are aliases
    // of changeOfDateInUpdate_XTv — consolidated in UpdateDeleteUnit
    public TextView EtiquetaFechaNueva_XTv;
    public TextView etiquetadateInUpdate_XTv;
    public TextView numeroConsecutivoDocEnEdicion_XTv;

    // =========================================================
    // SECTION 16 — Views: Buttons and CheckBoxes
    // =========================================================
    public Button seeButtons_XB;
    public Button salir_XBt;
    public Button salidaEsteFragment_XBt;
    public Button eliminaDocumento_XBt;
    public Button guardarCambiosALaBD;
    public Button limpiarCamposRegistro_XBt;
    public Button cleanSinCambiosInBD_XBt;
    public Button cleanPasteQueryAccount_XChB;
    public Button pegarValor_XChB;
    public Button pegarDescripcion_XChB;
    public Button pegarCuentaSpinner_XChB;
    public Button pegarValorAnterior_XChB;
    public Button pegarDescripcionAnterior_XChB;
    public Button pegarCuetaAnterior_XChB;
    Button calculadoraLibre_XBt;
    public ImageButton cerrarCalendario_XBt;
    public CheckBox assignedOtherDateInCreateNew_XChB;
    public CheckBox assignedDateInTemplate_XChB;
    public CheckBox assignedOtherDateInUpdate_XChB;
    public CheckBox limpiarDocumentoModificar_XChB;
    public CheckBox copyPasteDescriptionTemplate_XChb;
    public CheckBox seeAccountsXChB;

    // =========================================================
    // SECTION 17 — Views: FAB and animators
    // =========================================================
    public ExtendedFloatingActionButton fabModificar;
    ObjectAnimator               fabPulseAnimator;
    ObjectAnimator               fabColorAnimator;

    // =========================================================
    // SECTION 18 — TextWatchers and BroadcastReceiver
    // =========================================================
    BroadcastReceiver cuentasActualizadasReceiver;
    PopupWindow       popupValidacion;

    // =========================================================
    // SECTION 19 — Cursor and misc legacy
    // =========================================================
    public Cursor llamadaCursorUnDocumento;
    public int siguienteDocEnAdicionar_Integer;

    // Variables de snapshot — se actualizan mientras las vistas están vivas
    private A5_CacheManager.Encabezado encabezadoSnapshot = null;
    private ArrayList<A3_2_TipoTransaccionesGetsYSets> listaSnapshot = null;

    // Variable de instancia en F1
    private Bundle savedInstanceState;
    public boolean estaRestaurandoCanalA = false;

    private int filaContador = 0; // declara este campo en la clase

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setCancelable(true); // Establecer como no modal, sale del dialogoFragment a un click fuera del dialogo
        // ✅ Guardar referencia para usarla en onStart()
        this.savedInstanceState = savedInstanceState;
    }

    @SuppressLint("MissingInflatedId")
    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, final ViewGroup container, Bundle savedInstanceState) {
        View inflarViews_View = inflater.inflate(R.layout.f1_1_crud_documento, container, false);

        // 🛡️ RECUPERACIÓN: Si el maletín no está vacío, recuperamos el ID
        if (savedInstanceState != null) {
            currentRadioButtonId = savedInstanceState.getInt("ID_RADIO_GUARDADO");
            estaRestaurando = true;
            esReanudacionDeSistema = true;  // ← agregar esta línea
        } else {
            SharedPreferences prefs = getContext().getSharedPreferences(
                    "MyAppPreferences", Context.MODE_PRIVATE);
            currentRadioButtonId = prefs.getInt(
                    "lastSelectedRadioButtonId", R.id.create_XRb);
            esReanudacionDeSistema = false;  // ← agregar esta línea
        }

        // Localizamos el TextView que servirá de botón secreto
        //TextView tvOpciones = inflarViews_View.findViewById(R.id.opcionesDeTrabajo_XTv);
        Button btCacheBackup = inflarViews_View.findViewById(R.id.cacheBackup_XBt);

        // Configuramos el clic largo
        /*tvOpciones.setOnLongClickListener(v -> {
            abrirVisorDeCache();
            return true; // Indica que el evento fue manejado
        });*/

        btCacheBackup.setOnClickListener(v -> {
            // Sin RadioButton — muestra toda la caché con tabs
            A9_VisorTablasDialogo.newInstance()
                    .show(getChildFragmentManager(), "visor_debug");
        });
        cacheBackupBadge_XTv = inflarViews_View.findViewById(R.id.cacheBackupBadge_XTv);
        actualizarBadgeCache();

        Button btAuditoriaClasificacion = inflarViews_View.findViewById(R.id.auditoriaClasificacion_XBt);
        if (btAuditoriaClasificacion != null) {
            btAuditoriaClasificacion.setOnClickListener(v -> {
                A11_AuditoriaClasificacionDialogo.newInstance()
                        .show(getChildFragmentManager(), "auditoria_clasificacion");
            });
        }
        auditoriaClasificacionBadge_XTv = inflarViews_View.findViewById(R.id.auditoriaClasificacionBadge_XTv);
        actualizarBadgeAuditoria();

        calculadora_Fragment = new F6_Calculadora();

        valorRecibidoResultadoCalculadora_XTv = (TextView) inflarViews_View.findViewById(R.id.valorRecibidoResultadoCalculadora_XTv);
        calculadoraLibre_XBt = inflarViews_View.findViewById(R.id.calculadoraLibre_XBt);
        contenidoCalculadora_XTv = (TextView) inflarViews_View.findViewById(R.id.contenidoCalculadora_XTv);

        //Declaracion de instacias generales de las clases
        a22QueryManager = new A22_QueryManager(getActivity());
        calculator = new B11_DocumentCalculator(getActivity());
        uiState    = new B14_UIStateController(this);
        navManager = new B13_NavigationManager(this);
        persistence = new B12_DocumentPersistence(this);

        //Ejecutar metodos

        crearCarpetaDeLaAppBalance();
        insertarCuentaVacia();

        transacciones_crud_XCL = inflarViews_View.findViewById(R.id.transacciones_crud_XCL);
        areaButtons_XLL = (LinearLayout) inflarViews_View.findViewById(R.id.areaButtons_XLL);

        new CrudOptionsUnit(this).setup(inflarViews_View);
        new CreateNewUnit(this).setup(inflarViews_View);
        new CreateTemplateUnit(this).setup(inflarViews_View);
        new UpdateDeleteUnit(this).setup(inflarViews_View);
        new ExecuteButtonsUnit(this).setup(inflarViews_View);
        new RecordDocumentUnit(this).setup(inflarViews_View);
        new CalendarioUnit(this).setup(inflarViews_View);
        new SeeDocumentUnit(this).setup(inflarViews_View);
        new ControlAccountsUnit(this).setup(inflarViews_View);
        setVisibilityGoneTodo();

        if (listaDocumento_ArrayLTT.size() == 0) {
            consecutivoItemRegistro_XTv.setText("0/0");
        }

       //instancias a llamada de otras clases
        ayudante_Class = new A1_1_AyudanteBD(getActivity(), balanceSqlite_String_PSF, null, version1BalanceSqlite_int_PSF);
        metodosVarios_Class = new A99_MetodosVarios(getActivity());
        dateCurrent_ArrayInteger = metodosVarios_Class.fechasYHoras();

        //Fechas
        Calendar cal = Calendar.getInstance();
        fechaInicialEnAdicionar_Date = cal.getTime();
        SimpleDateFormat formatoFecha = new SimpleDateFormat("yyyy-MM-dd");
        fechaFormateada_String = formatoFecha.format(fechaInicialEnAdicionar_Date);
        dateInCreateNew_XTv.setText(fechaFormateada_String);

        // ✅ PASO 1: Cargar primero los datos
        dynamicQueryByAllAccountAz();  // ← Mover aquí arriba

        // PASO 2: Ahora sí usar resultadoCuentasOrdenAZ con seguridad
        accountAllAz_List = null;
        if (resultadoCuentasOrdenAZ != null && !resultadoCuentasOrdenAZ.getDatos().isEmpty()) {
            accountAllAz_List = resultadoCuentasOrdenAZ.getDatos();
        } else {
            accountAllAz_List = new ArrayList<>();  // ← Lista vacía en lugar de null
            if (resultadoCuentasOrdenAZ != null) {
                A1BASES.A47_Aviso.makeText(getActivity(), resultadoCuentasOrdenAZ.getMensaje(), Toast.LENGTH_LONG).show();
            }
        }

// PASO 3: Crear el Adapter (ahora accountAllAz_List nunca será null)
        consultacuentasOrdenAscendente_List_ArrayAdapter = new ArrayAdapter<>(
                getActivity(),
                android.R.layout.simple_list_item_multiple_choice,
                accountAllAz_List
        );
        consultacuentasOrdenAscendente_List_ArrayAdapter.notifyDataSetChanged();

        dynamicQueryByAzAccountReconciliable();

        cuentaConciliacion_XSp.setSelection(0);


        salidaEsteFragment_XBt.setVisibility(View.VISIBLE);
        ocultarTeclado();

        sumarItemListaDocumento();
        actualizarSumasListado();

        dynamicQuerySumByAccountAcordingToArgument();
        numerarDocumentoConsecutivo();

        try {

            numeroConsecutivoDocEnEdicion_XTv.setText(String.format("%04d", Integer.parseInt(documentoRecibido_Resultado_String)));

        } catch (Exception e) {

        }

        // ⭐ (1-ene-2027, BD v48) teclado numérico con coma y punto
        A1BASES.A54_Dinero.campoDinero(valor_XEt, true);
        A1BASES.A54_Dinero.campoDinero(inputPhysicalVsAccounting_XEt, false);
        A1BASES.A54_Dinero.letraAlEscribir(valor_XEt, 22, 5);
        A1BASES.A54_Dinero.letraAlEscribir(inputPhysicalVsAccounting_XEt, 14, 7);
        setupCampoConCalculadora(valor_XEt);
        setupCampoConCalculadora(inputPhysicalVsAccounting_XEt);

        if (calculadoraLibre_XBt != null) {
            calculadoraLibre_XBt.setOnClickListener(v -> mostrarCalculadoraLibre());
        }
//4
        // ===== EN onCreateView o onViewCreated =====
        fabModificar = inflarViews_View.findViewById(R.id.fabModificar);

        fabModificar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Tu lógica de guardar modificación
                guardarModificacion();
            }
        });

        // Esperar a que el layout esté completamente dibujado
        // ⭐ (14-nov): el FAB ya no se usa (ver actualizarUIModificacion); botones de la fila nueva.
        fabModificar.setVisibility(View.GONE);
        View guardarItem = inflarViews_View.findViewById(R.id.guardarItem_XBt);
        View cancelarItem = inflarViews_View.findViewById(R.id.cancelarItem_XBt);
        if (guardarItem != null) guardarItem.setOnClickListener(v -> guardarModificacion());
        if (cancelarItem != null) cancelarItem.setOnClickListener(v -> {
            cancelarModoModificacionSiActivo();
            ocultarTeclado();
        });

        seeButtons_XB.setOnClickListener(new View.OnClickListener()
        {
            @Override
            public void onClick (View v){
                setvisibleCreateDespuesDeEditar();
            }
        });

        // ✅ DETECTAR si viene de VerItemTransaccion
        Bundle bundle = getArguments();
        if (bundle != null && bundle.getBoolean("fromVerItemTransaccion", false)) {
            vieneDeVerItemTransaccion = true; // ⭐ Activar bandera ANTES de procesar
            bundleF3_2Pendiente = true;

            // CORRECCIÓN (bug reportado 2026-09-12): cuando esta instancia se
            // crea NUEVA desde A11_AuditoriaClasificacionDialogo (caso "se
            // abrió desde Informes", no desde dentro de F1_CrudDocumento), el
            // bundle puede traer también el ítem puntual con el error
            // ("keyItemNumber") — hay que guardarlo en
            // itemPendienteDeAuditoria_String ANTES de procesar el bundle de
            // Canal D, igual que ya hace cargarDocumentoDesdeAuditoria() para
            // cuando se reutiliza la instancia existente. Sin esto, el campo
            // se quedaba en null en toda instancia nueva y el auto-abrir del
            // ítem nunca ocurría viniendo de Informes.
            String itemPendienteDesdeArgumentos = bundle.getString("keyItemNumber");
            if (itemPendienteDesdeArgumentos != null && !itemPendienteDesdeArgumentos.isEmpty()) {
                itemPendienteDeAuditoria_String = itemPendienteDesdeArgumentos;
            }

            // Procesar el bundle en el siguiente frame para asegurar que las vistas estén listas
            inflarViews_View.post(() -> {
                recibirBundleDeVerItemTransaction(bundle);
            });
        }

        //ojo2
        // ⭐ REGISTRAR EL RECEIVER
        cuentasActualizadasReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                // Actualizar los spinners/autocomplete cuando se notifique
                actualizarTodosLosAdaptadores();
            }
        };

        LocalBroadcastManager.getInstance(getActivity())
                .registerReceiver(cuentasActualizadasReceiver,
                        new IntentFilter("CUENTAS_ACTUALIZADAS"));

        // En onViewCreated() o donde inicializas listaDocumento_XLv

        GestureDetector gestureDetector = new GestureDetector(getContext(),
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        int pos = listaDocumento_XLv.pointToPosition((int) e.getX(), (int) e.getY());
                        if (pos != ListView.INVALID_POSITION
                                && pos < listaDocumento_ArrayLTT.size()) {
                            mostrarCamposItem(listaDocumento_ArrayLTT.get(pos));
                        }
                        return true;
                    }
                });

        listaDocumento_XLv.setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            // Al envolver toda la pantalla en un NestedScrollView (para que
            // funcionara el scroll de página en horizontal — ver el
            // comentario en f1_1_crud_documento.xml) ese scroll exterior
            // empezó a "robarse" el arrastre vertical dentro de esta lista,
            // en vez de dejarla desplazarse ella misma. Mientras el dedo
            // esté sobre listaDocumento_XLv le pedimos al padre que NO
            // intercepte el gesto, para que sea la lista la que haga scroll;
            // se libera al soltar el dedo para no bloquear el scroll de
            // página en el resto de la pantalla.
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                    }
                    break;
            }
            return false; // false = no bloquea touch ni long press existentes
        });

        return inflarViews_View;
    }


    private void mostrarCamposItem(A3_2_TipoTransaccionesGetsYSets item) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 48);

        // ✅ Título con número de item y cuenta
        TextView tvTitulo = new TextView(getContext());
        tvTitulo.setText("Registro " + item.tipoT_2DocumentItems_String
                + "  —  " + item.tipoT_3Accout_String);
        tvTitulo.setTextSize(16);
        tvTitulo.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitulo.setTextColor(Color.parseColor("#425DF6")); // ✅ color azul
        tvTitulo.setGravity(Gravity.CENTER);                // ✅ centrado
        tvTitulo.setPadding(0, 0, 0, 24);
        layout.addView(tvTitulo);

        // ⭐ CAMBIO (10-nov, Jorge): campos del modelo actual. Se quitan los que ya no existen en
        // la BD (c4 Signo: el signo va en el valor desde v21; c10/c11 Grupo1/Grupo2 desde v13;
        // c13 desde v19) y se agregan los que sí: cuenta_id, tipo de cuenta, inventario y el id
        // de la transacción (vacío si el registro aún no se ha guardado).
        String tipoCuenta = item.tipoT_17TipoCuentaNombre_String;
        if ((tipoCuenta == null || tipoCuenta.trim().isEmpty()) && item.tipoT_16TipoCuentaId_Long != null) {
            tipoCuenta = "id " + item.tipoT_16TipoCuentaId_Long;
        }
        agregarFila(layout, "Documento",      item.tipoT_1NumberDocument_String);
        agregarFila(layout, "Ítem",           item.tipoT_2DocumentItems_String);
        agregarFila(layout, "Cuenta",         item.tipoT_3Accout_String);
        agregarFila(layout, "cuenta_id",      item.tipoT_14CuentaId_Long != null
                ? String.valueOf(item.tipoT_14CuentaId_Long) : null);
        agregarFila(layout, "Tipo de cuenta", tipoCuenta);
        agregarFila(layout, "Valor",          item.tipoT_5Value_Integer != null
                ? A1BASES.A54_Dinero.texto(item.tipoT_5Value_Integer) : null);
        agregarFila(layout, "Descripción",    item.tipoT_6Description_String);
        agregarFila(layout, "Fecha y hora",   item.tipoT_7TimeOfProcess_String);
        agregarFila(layout, "Fecha del doc.", item.tipoT_8DateOfDocument_Integer != null
                ? String.valueOf(item.tipoT_8DateOfDocument_Integer) : null);
        agregarFila(layout, "Fecha de modif.", item.tipoT_9DateUpdateDocument_String);
        agregarFila(layout, "Cerrable",       "Cerrable".equals(item.tipoT_12AccountWhitFlag_String) ? "Sí" : "No");
        if (item.tipoT_18ConInventario_Boolean != null) {
            agregarFila(layout, "Con inventario", item.tipoT_18ConInventario_Boolean ? "Sí" : "No");
        }
        agregarFila(layout, "transaccion_id", item.tipoT_15TransaccionId_Long != null
                ? String.valueOf(item.tipoT_15TransaccionId_Long) : "(sin guardar)");

        // ─────────────────────────────────────────────────────────────────
        // "Modificar este registro" — antes (hasta el commit anterior) este
        // botón quitaba el ítem de la lista y precargaba los campos de
        // REGISTRO NUEVO (cuenta_XAtv), para que el usuario lo agregara de
        // nuevo. Jorge notó (2026-09-12) que eso usaba un mecanismo distinto
        // al de "Modificar" del long-press (que usa cuenta_XSp) — dos caminos
        // para lo mismo, y el nuevo (agregar) fue el que tuvo el bug de la
        // cuenta equivocada.
        //
        // Al revisar de nuevo: la razón original para NO reusar "Modificar"
        // (evitar reabrir el bug de Grupo1/Grupo2 no refrescado) ya no aplica
        // — ese bug se corrigió hace varios commits directamente en
        // guardarModificacion() (ver B12_DocumentPersistence, sección 6): ahí
        // SIEMPRE se re-consulta Grupo1/Grupo2 frescos de "cuentas" para la
        // cuenta seleccionada al guardar. Y "Modificar" solo permite cambiar
        // valor/signo/cuenta/descripcion — nunca Grupo1/Grupo2 a mano — así
        // que no reabre el riesgo de edición libre que preocupaba a Jorge.
        //
        // Por eso ahora este botón simplemente entra al mismo "modo
        // modificación" que usa el long-press → "Modificar" (ver
        // SeeDocumentUnit.handleItemAction, case 0), pre-cargado con este
        // ítem — es un atajo directo desde el detalle/auditoría a ese mismo
        // camino ya probado, con una sola cuenta_XSp / un solo botón de
        // confirmar (el FAB, que llama guardarModificacion()) para toda la
        // app. El ítem NO se quita de la lista; se edita en su lugar.
        Button btCorregirYVolverARegistrar = new Button(getContext());
        btCorregirYVolverARegistrar.setText("✏️ Modificar este registro");
        btCorregirYVolverARegistrar.setOnClickListener(v -> {
            int posicion = listaDocumento_ArrayLTT.indexOf(item);
            if (posicion < 0) {
                A1BASES.A47_Aviso.makeText(getActivity(),
                        "No se encontró el registro en la lista (¿ya se corrigió?)",
                        Toast.LENGTH_LONG).show();
                dialog.dismiss();
                return;
            }

            entrarModoModificacionDesdeItem(posicion);

            A1BASES.A47_Aviso.makeText(getActivity(),
                    "Modo modificación — revisa los campos y confirma con el botón flotante",
                    Toast.LENGTH_LONG).show();

            dialog.dismiss();
        });
        LinearLayout.LayoutParams lpBoton = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpBoton.setMargins(0, 32, 0, 0);
        btCorregirYVolverARegistrar.setLayoutParams(lpBoton);
        A1BASES.A31_EstiloBoton.accion(btCorregirYVolverARegistrar); // ⭐ (16-nov) estilo único de botones
        layout.addView(btCorregirYVolverARegistrar);

        scroll.addView(layout);
        dialog.setContentView(scroll);
        dialog.show();
    }


    private void agregarFila(LinearLayout parent, String campo, String valor) {
        LinearLayout fila = new LinearLayout(getContext());
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setPadding(16, 20, 16, 20);

        // ✅ Filas alternas: blanco suave y azul muy claro
        int colorFondo = (filaContador % 2 == 0)
                ? Color.parseColor("#F0F4FF")  // azul pálido
                : Color.parseColor("#FFFFFF"); // blanco
        fila.setBackgroundColor(colorFondo);
        filaContador++;

        TextView tvCampo = new TextView(getContext());
        tvCampo.setText(campo);
        tvCampo.setTypeface(null, android.graphics.Typeface.BOLD);
        tvCampo.setTextColor(Color.parseColor("#425DF6")); // ✅ etiqueta en azul
        tvCampo.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f));

        TextView tvValor = new TextView(getContext());
        tvValor.setText(valor != null ? valor : "—");
        tvValor.setTextColor(Color.parseColor("#222222")); // gris oscuro legible
        tvValor.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1.8f));

        fila.addView(tvCampo);
        fila.addView(tvValor);
        parent.addView(fila);
    }

    private void abrirVisorDeCache() {
        // 1. Preguntamos DIRECTAMENTE al RadioGroup qué hay marcado AHORA
        int idSeleccionado = optionsDoc_XRg.getCheckedRadioButtonId();

        // 2. Convertimos ese ID al ID de área (1, 2 o 3)
        int areaActual = A5_CacheManager.radioButtonToAreaId(
                idSeleccionado,
                R.id.create_XRb,
                R.id.template_XRb,
                R.id.updateDelete_XRb
        );

        // 🛡️ SEGURIDAD: Si por alguna razón no hay nada marcado, no abrimos el visor con 0
        if (areaActual <= 0) {
            // Opcional: un Log o Toast indicando que no hay área seleccionada
            return;
        }

        // 3. Enviamos el área real al Visor
        // Usamos el '2' para ver el ENCABEZADO (como querías)
        A9_VisorTablasDialogo.newInstance(2, areaActual)
                .show(getChildFragmentManager(), "visor_debug");

    }

    private void actualizarTodosLosAdaptadores() {
        if (!isAdded() || getActivity() == null) return;
        dynamicQueryNameAzAllAccount(cuenta_XAtv);
        dynamicQueryNameAzAllAccount(cuenta_XSp);
        dynamicQueryNameAzAllAccount(consultaPorCuentaYFechaEnOtroFragment_XSp);
        dynamicQueryNameAzAllAccount(buscarCuentaParaTransaccionest_XAT);

        // ✅ AGREGAR ESTA LÍNEA — actualizar también el spinner de conciliación
        dynamicQueryByAzAccountReconciliable();
    }

    public void protegerSpinnersVacios() {
        // Lista de TODOS tus spinners críticos
        Spinner[] spinners = {
                cuentaConciliacion_XSp,
                signo_XSp
                // Agrega aquí otros spinners que uses en las áreas
        };

        for (Spinner sp : spinners) {
            if (sp != null && (sp.getAdapter() == null || sp.getAdapter().isEmpty())) {
                // Asignar adaptador dummy temporal
                ArrayAdapter<String> dummyAdapter = new ArrayAdapter<>(
                        getActivity(),
                        android.R.layout.simple_spinner_item,
                        new String[]{""}
                );
                sp.setAdapter(dummyAdapter);
            }
        }
    }

    private void posicionarFABRelativoABoton() {
        // Buscar el botón de referencia (ajusta el ID según tu layout)
        View botonReferencia = getView().findViewById(R.id.salir_XBt);

        if (botonReferencia != null && fabModificar != null) {

            // Obtener la posición del botón de referencia
            int[] locationReferencia = new int[2];
            botonReferencia.getLocationInWindow(locationReferencia);

            // Obtener parámetros del FAB
            CoordinatorLayout.LayoutParams params =
                    (CoordinatorLayout.LayoutParams) fabModificar.getLayoutParams();

            // Calcular la posición: debajo del botón + separación
            int nuevaPosicionTop = locationReferencia[1] +
                    botonReferencia.getHeight() +
                    dpToPx(16); // 16dp de separación

            // Ajustar considerando la posición del CoordinatorLayout
            View coordinatorLayout = getView().findViewById(R.id.layoutPrincipal_XCl);
            if (coordinatorLayout != null) {
                int[] locationCoordinator = new int[2];
                coordinatorLayout.getLocationInWindow(locationCoordinator);
                nuevaPosicionTop -= locationCoordinator[1];
            }

            // Aplicar la nueva posición
            params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            params.topMargin = nuevaPosicionTop;
            params.leftMargin = dpToPx(16);
            params.rightMargin = dpToPx(16);

            fabModificar.setLayoutParams(params);

        }
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    public void iniciarModoModificacion(int posicion) {

        A1BASES.A47_Aviso.makeText(getActivity(), "Iniciando modo modificación al inicio", Toast.LENGTH_SHORT).show();

        enModoModificacion = true;

        // Guardar la cuenta original antes de modificar
        cuentaOriginalEnModificacion = listaDocumento_ArrayLTT.get(posicion).tipoT_3Accout_String;

        // Configurar UI para modo modificación
        // ⭐ CAMBIO (14-nov, Jorge): el autocomplete de cuenta queda VISIBLE con la cuenta del ítem
        // y es la base para cambiarla (escribiendo o eligiendo de su lista). Antes se ocultaba y
        // solo se podía cambiar con el spinner.
        cuenta_XAtv.setVisibility(View.VISIBLE);
        cuenta_XAtv.setText(cuentaOriginalEnModificacion);
        cuenta_XAtv.dismissDropDown();
        pegarCuetaAnterior_XChB.setVisibility(View.GONE);
        // ⭐ (14-nov) INVISIBLE en vez de GONE: conserva su espacio y la fila queda alineada.
        pegarCuentaSpinner_XChB.setVisibility(View.INVISIBLE);

        // ✅ MOSTRAR Y ANIMAR EL FAB
        animarBotonModificar();

    }

    public void finalizarModoModificacion() {
        enModoModificacion = false;
        cuentaOriginalEnModificacion = "";

        // Detener animaciones
        animarBotonModificar();
        cuenta_XAtv.setVisibility(View.VISIBLE);
        cuenta_XAtv.setText(""); // Limpiar
        // (11-nov) pegarCuetaAnterior_XChB queda oculto: el ↻ de cuenta hace también "anterior".
        pegarCuentaSpinner_XChB.setVisibility(View.VISIBLE);
    }

    // ─────────────────────────────────────────────────────────────────
    // Reutiliza EXACTAMENTE la secuencia de
    // SeeDocumentUnit.handleItemAction(0, posicion) ("Modificar" del
    // long-press sobre listaDocumento_XLv) para poder entrar al mismo modo
    // modificación desde otro punto de entrada (el botón "Modificar este
    // registro" del detalle de un ítem — mostrarCamposItem()). No se tocó
    // SeeDocumentUnit porque su método es privado y no vale la pena exponerlo
    // solo para esto; los campos que usa ya son todos de este mismo fragment.
    //
    // OJO con el orden: cuenta_XSp.setSelection(...) se llama ANTES de
    // iniciarModoModificacion(posicion) (que recién ahí pone
    // enModoModificacion = true) — igual que en el original. Esto es a
    // propósito: Spinner difiere el aviso onItemSelected (lo publica, no lo
    // llama de inmediato), así que para cuando esa notificación realmente se
    // dispara, enModoModificacion ya es true y se entra por la rama segura
    // de RecordDocumentUnit.setupCuentaSpinner() (la que NO auto-registra).
    // Si se invierte el orden, se reabre el bug que ya se corrigió en el
    // botón "Corregir y volver a registrar".
    private void entrarModoModificacionDesdeItem(int posicion) {
        if (!listaDocumento_ArrayLTT.isEmpty()) {
            consecutivoItemRegistro_XTv.setText(
                    "Item:\n" + listaDocumento_ArrayLTT.get(posicion).tipoT_2DocumentItems_String
                            + "/" + listaDocumento_ArrayLTT.size());
        } else {
            consecutivoItemRegistro_XTv.setText("0/0");
        }
        consecutivoRegistroAModificar_StringStatic =
                listaDocumento_ArrayLTT.get(posicion).tipoT_2DocumentItems_String;

        int valor = listaDocumento_ArrayLTT.get(posicion).tipoT_5Value_Integer;
        valor_XEt.setText(A1BASES.A54_Dinero.editable(Math.abs(valor)));
        signo_XSp.setSelection(
                signos_ListString.indexOf(
                        listaDocumento_ArrayLTT.get(posicion).tipoT_4Sign_String));
        descripcion_XAtv.setText(
                listaDocumento_ArrayLTT.get(posicion).tipoT_6Description_String);
        cuenta_XSp.setSelection(
                accountAllAz_List.indexOf(
                        listaDocumento_ArrayLTT.get(posicion).tipoT_3Accout_String));

        iniciarModoModificacion(posicion);
        digitarFisicoVsSaldoConciliacion();
        actualizarTotales();
        actualizarListView();

        actualizarUIModificacion(); // ⭐ (14-nov) en lugar del botón flotante
    }

    private void setupCampoConCalculadora(final EditText campo) {
        if (campo == null) return;

        // Long click: abrir calculadora y recordar qué campo la llamó
        campo.setOnLongClickListener(v -> {
            campoActivo = campo;
            mostrarCalculadoraDesdeCampo();
            return true; // Consumir el evento
        });

        // Click simple: opcional, puedes agregar lógica adicional
        campo.setOnClickListener(v -> {
        });
    }

    private void mostrarCalculadoraDesdeCampo() {
        if (getFragmentManager() == null) return;

        // Usar factory method con callback
        F6_Calculadora calculadora = F6_Calculadora.newInstanceDesdeCampo((A8_CalculadoraCallback) this);
        calculadora.show(getFragmentManager(), "calculadora_desde_campo");
    }

    /**
     * Muestra la calculadora en modo "libre" (sin campo asociado)
     * Solo para cálculos generales
     */
    private void mostrarCalculadoraLibre() {
        if (getFragmentManager() == null) return;

        // Usar factory method sin callback
        F6_Calculadora calculadora = F6_Calculadora.newInstanceLibre();
        calculadora.show(getFragmentManager(), "calculadora_libre");
    }

    /**
     * (Opcional) Se ejecuta si el usuario cancela la calculadora sin usar el resultado.
     * Por defecto no hace nada, pero puedes override para agregar lógica.
     */
    @Override
    public void onCalculadoraCancelada() {
        // Puedes agregar lógica aquí si necesitas
        // Por ejemplo: mostrar un Toast, limpiar algo, etc.
        campoActivo = null;
    }

    public void mostrarCalculadora() {
        F6_Calculadora fragmentF7 = new F6_Calculadora();
        fragmentF7.show(getFragmentManager().beginTransaction(), "llamadoDesdeF1");
    }

    // ⭐ REORDEN UX — v16 fix (1-oct, a pedido de Jorge): este método ocultaba cuenta_XGL
    // (cuenta_XAtv + cuenta_XSp) hasta que valor+descripción+signo estuvieran llenos — correcto
    // en el orden VIEJO (valor, descripción, signo, cuenta — cuenta era el último campo, así que
    // tenía sentido revelarlo al final). Con el reorden v16 (descripción, cuenta, valor, signo),
    // cuenta es el SEGUNDO campo: valor y signo todavía no se han tocado cuando el usuario llega
    // aquí, así que esta condición nunca se cumplía y cuenta_XGL quedaba oculto todo el tiempo
    // (reportado por Jorge, con captura de pantalla). Por ahora, a su pedido explícito, se deja
    // de ocultar cualquiera de los 4 campos del formulario para evitar confusiones — se puede
    // retomar una revelación progresiva más adelante, ya rediseñada para el nuevo orden, si hace
    // falta.
    public void seeGridLAyoutAccount() {
        cuenta_XGL.setVisibility(View.VISIBLE);
    }

    private void dynamicQueryLastDocument() {

        A23_QueryResult<String> resultado = a22QueryManager.queryTransactionsEndDocument();

        if (resultado.getDatos() != null && !resultado.getDatos().isEmpty()) {
            documentoRecibido_Resultado_String = resultado.getDatos().get(0);
        } else {
            documentoRecibido_Resultado_String = null; // numerarDocumentoConsecutivo() ya maneja este caso
        }

    }

    // ANTES: creaba un QueryManager local nuevo — redundante, ya existe f1.queryManager
    public void dynamicQueryByAzAccountReconciliable() {
        // DESPUÉS: usar queryManager existente
        A23_QueryResult<String> cuentasConiliablesAz = a22QueryManager.queryAzConciliablesAccountsWithFilter();
        cuentasConciliablesAZ_List = cuentasConiliablesAz.getDatos();

        cuentasConciliablesAZ_List.add("");
        cuentasConciliablesAZ_List.add("1 No conciliar");

        adaptadorCuentasConciliables = new ArrayAdapter<>(
                getActivity(),
                android.R.layout.simple_list_item_multiple_choice,
                cuentasConciliablesAZ_List);
        adaptadorCuentasConciliables.notifyDataSetChanged();
        cuentaConciliacion_XSp.setAdapter(adaptadorCuentasConciliables);
        ordenAzZaPorCuentaConciliacion(ascending_Boolean);
    }

    public void dynamicQueryByDescriptionWithoutRepetition(View miVista) {

        // Validar que la vista no sea nula
        if (miVista == null) {
            return;
        }

        // Validar que la vista sea AutoCompleteTextView
        if (!(miVista instanceof AutoCompleteTextView)) {
            return;
        }

        // Obtener los datos de la consulta
        A23_QueryResult detalleTransacciones_Resultado_Consulta = a22QueryManager.queryTransactionsByDescriptions();

        // Validar que la consulta no haya fallado
        if (detalleTransacciones_Resultado_Consulta == null) {
            return;
        }

        List<String> detalleTransacciones_List_Resultado = detalleTransacciones_Resultado_Consulta.getDatos();

        // Validar que la lista tenga datos
        if (detalleTransacciones_List_Resultado == null || detalleTransacciones_List_Resultado.isEmpty()) {
            return;
        }

        // Crear el adaptador
        final ArrayAdapter<String> adaptadorDescripcion = new ArrayAdapter<>(
                getActivity(), android.R.layout.simple_list_item_1, detalleTransacciones_List_Resultado
        );

        adaptadorDescripcion.notifyDataSetChanged();

        // Asignar el adaptador a la vista
        ((AutoCompleteTextView) miVista).setAdapter(adaptadorDescripcion);

        // Confirmar en Logcat
    }

    public void dynamicQueryByDescriptionPlantillaOnly(View miVista) {

        if (miVista == null || !(miVista instanceof AutoCompleteTextView)) return;

        // ✅ Ahora usa queryManager que sí tiene acceso a la DB
        if (!a22QueryManager.tablaExiste("transacciones")) {
            return;
        }

        // ⭐ CAMBIO (15-nov, plantillas P1): con plantillas nuevas, el autocomplete muestra solo
        // esas (activas, por uso reciente). Sin ninguna todavía, la lista antigua de siempre.
        List<A1BASES.A27_Plantillas.Plantilla> nuevas = A1BASES.A27_Plantillas.listarActivas(getContext());
        if (!nuevas.isEmpty()) {
            List<String> nombres = new ArrayList<>();
            for (A1BASES.A27_Plantillas.Plantilla p : nuevas) nombres.add(p.nombre);
            ArrayAdapter<String> adaptadorNuevas = new ArrayAdapter<>(getActivity(),
                    android.R.layout.simple_list_item_1, nombres);
            ((AutoCompleteTextView) miVista).setAdapter(adaptadorNuevas);
            ((AutoCompleteTextView) miVista).setThreshold(1);
            return;
        }

        A23_QueryResult<String> plantillas_Resultado_Consulta =
                a22QueryManager.queryTransactionsByDescriptionsWithPlantillaFilter();

        if (plantillas_Resultado_Consulta == null) return;

        List<String> plantillas_List_Resultado = plantillas_Resultado_Consulta.getDatos();

        if (plantillas_List_Resultado == null || plantillas_List_Resultado.isEmpty()) {
            A1BASES.A47_Aviso.makeText(getActivity(), "No hay plantillas disponibles", Toast.LENGTH_SHORT).show();
            return;
        }

        final ArrayAdapter<String> adaptadorPlantillas = new ArrayAdapter<>(
                getActivity(),
                android.R.layout.simple_list_item_1,
                plantillas_List_Resultado
        );

        adaptadorPlantillas.notifyDataSetChanged();
        ((AutoCompleteTextView) miVista).setAdapter(adaptadorPlantillas);
        ((AutoCompleteTextView) miVista).setThreshold(2);
    }

    public void dynamicQueryNameAzAllAccount(View miVista) {

        if (!isAdded() || getActivity() == null) return; // ← guardia de seguridad

        // Obtener los datos
        A23_QueryResult cuentasAz_Result = a22QueryManager.queryAzAllAccounts();
        accountAllAz_List = cuentasAz_Result.getDatos();

        ordenAzZaPorCuentaConciliacion(ascending_Boolean);

        // Determinar el tipo de vista
        boolean esSpinner = (miVista instanceof Spinner);
        int layoutItem = esSpinner ? android.R.layout.simple_list_item_multiple_choice : android.R.layout.simple_list_item_1;

        // Crear el adaptador
        ArrayAdapter<String> adaptadorCuentas = new ArrayAdapter<>(getActivity(), layoutItem, accountAllAz_List);

        adaptadorCuentas.notifyDataSetChanged();

        // Asignar el adaptador a la vista correspondiente
        if (miVista instanceof Spinner) {
            ((Spinner) miVista).setAdapter(adaptadorCuentas);
        } else if (miVista instanceof AutoCompleteTextView) {
            ((AutoCompleteTextView) miVista).setAdapter(adaptadorCuentas);
        }

    }

    public void dynamicQueryByDocumentinUpdate() {
        A23_QueryResult documentoAz = a22QueryManager.queryTransacitonsAzDocuments();
        documentosAz_Lista_Resultado = documentoAz.getDatos();
        adapterConsecutivoDocAz = new ArrayAdapter<>(
                getActivity(),
                android.R.layout.simple_list_item_1,
                documentosAz_Lista_Resultado);
        adapterConsecutivoDocAz.notifyDataSetChanged();
        // NOTA: setAdapter al AutoComplete lo hace UpdateDeleteUnit en loadInitialData()
        // No se asigna aquí para no crear dependencia de vista en el método de query
    }

    public void dynamicQuerySumByAccountAcordingToArgument() {

        if (cuentaConciliacion_XSp == null || cuentaConciliacion_XSp.getAdapter() == null) {
            return;
        }
        cuentaConciliableASumar = cuentaConciliacion_XSp.getSelectedItem().toString();
        A23_QueryResult<Void> sumaPorCuenta = a22QueryManager.querySumTransactionsByAccount(cuentaConciliableASumar);
        $sAc = sumaPorCuenta.getSuma();

        // ⭐ (16-nov, Jorge): retirada la lista de revisión. Antes este cálculo quedaba después
        // de un "return" que salía si esa lista estaba vacía, y entonces sumaTransaccionesCuenta2
        // (el Saldo de conciliación, ver B12.digitarFisicoVsSaldoConciliacion) podía quedar
        // con el valor de una consulta anterior. Ahora se calcula siempre.
        cuentaConciliableASumar2 = cuentaConciliacion_XSp.getSelectedItem().toString();
        A23_QueryResult<Void> sumaPorCuenta2 = a22QueryManager.querySumTransactionsByAccount(cuentaConciliableASumar2);
        sumaTransaccionesCuenta2 = sumaPorCuenta2.getSuma();

    }

    public void dynamicQueryByAllAccountAz() {

        resultadoCuentasOrdenAZ = a22QueryManager.queryAzAllAccounts();
    }

    public void dynamicQueryTransactionOneDocument(String argumento_String) {

        leeDocODescricionRecibido_String = a22QueryManager.queryTransactionsByDocumentDescription(descripcionABuscarEnPlantilla_String);

        A23_QueryResult<A3_2_TipoTransaccionesGetsYSets> transaccionesUnDocumento_Result = a22QueryManager.queryTransactionsByDocument(
                argumento_String);
        transaccionesUnDocumento_ArrayListTT_Result = transaccionesUnDocumento_Result.getDatos();

    }

    public void dynamicQueryAtributtesAccount() {

        if (cuentaConciliacion_XSp == null ||
                cuentaConciliacion_XSp.getAdapter() == null ||
                cuentaConciliacion_XSp.getSelectedItem() == null) {
            atributosCuenta_ArrayS = new String[0];
            return;
        }

        cuentaRegistroInicial_String = cuentaConciliacion_XSp.getSelectedItem().toString().trim();

        if (cuentaRegistroInicial_String.isEmpty()) {
            atributosCuenta_ArrayS = new String[0];
            return;
        }

        A23_QueryResult<String[]> obtenerAtributo =
                a22QueryManager.queryAttributesByAccount(cuentaRegistroInicial_String);

        if (obtenerAtributo == null || obtenerAtributo.getAtributosCuenta() == null) {
            atributosCuenta_ArrayS = new String[0];
            return;
        }

        atributosCuenta_ArrayS = obtenerAtributo.getAtributosCuenta();
    }

    private void recibirBundleDeVerItemTransaction(Bundle bundle) {
        try {
            if (bundle == null) {
                return;
            }

            // 🔒 VALIDAR que venga de F3_2_VerItemTransaccion
            if (!bundle.getBoolean("fromVerItemTransaccion", false)) {
                return;
            }

            // ✅ Confirmar que la bandera sigue activa
            vieneDeVerItemTransaccion = bundle.getBoolean("fromVerItemTransaccion", false);

            // Procesar el documento recibido
            String documentoRecibido = bundle.getString("keyDocumentNumber");

            if (documentoRecibido != null && !documentoRecibido.isEmpty()) {

                // ─────────────────────────────────────────────────────────────
                // CANAL D — Decisión central.
                // Llegamos aquí porque el usuario eligió un documento en F2.
                // Siempre aterrizamos en Área 3 (updateDelete).
                // La decisión depende de si el slot 3 tiene backup previo.
                // NO tocar esta lógica desde Canal A, B ni C.
                // ─────────────────────────────────────────────────────────────

                // Restablecer bandera de salida — ya regresamos de F2
                saliendoHaciaF2 = false;

                int slotUpdate = A1_1_AyudanteBD.AREA_UPDATE; // = 3
                boolean hayBackupEnSlot3 = A5_CacheManager.existeCache(
                        getContext(), slotUpdate);
                if (!hayBackupEnSlot3) {
                    // ─────────────────────────────────────────
                    // ESCENARIO A — Slot 3 vacío. Carga directa.
                    // ─────────────────────────────────────────
                    cargarDocumentoEnArea3CanalD(documentoRecibido);
                    mostrarMensajeLightCanalD("Documento cargado en Área 3");

                } else {
                    // ─────────────────────────────────────────
                    // ESCENARIOS B / C — Slot 3 tiene backup.
                    // Sin diálogo: el documento en Edición pasa a Espera
                    // (slot 4) y el recibido entra en Edición (slot 3).
                    // ─────────────────────────────────────────
                    navManager.cargarNuevoYPasarEdicionAEspera(documentoRecibido);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            bundleF3_2Pendiente = false;
        }
    }

    /**
     * Punto de entrada para cargar un documento directamente en Área 3
     * (updateDelete) SIN pasar por el autocomplete
     * documentoABuscarParaEditar_XATv — usado desde
     * A11_AuditoriaClasificacionDialogo cuando el usuario toca una fila y
     * F1_CrudDocumento ya está abierto (el diálogo se abrió desde el botón
     * de este mismo fragmento).
     *
     * Reutiliza tal cual recibirBundleDeVerItemTransaction() — la misma
     * lógica de Canal D que ya maneja el caso "hay backup pendiente en
     * Área 3" cuando se llega desde F3_2_VerItemTransaccion — sin tocarla.
     */
    public void cargarDocumentoDesdeAuditoria(String numeroDocumento) {
        cargarDocumentoDesdeAuditoria(numeroDocumento, null);
    }

    /**
     * Igual que cargarDocumentoDesdeAuditoria(String), pero además, si se
     * indica numeroItem, abre automáticamente el detalle de ESE ítem
     * puntual (mostrarCamposItem) apenas termine de cargarse el documento
     * — así el usuario aterriza directo en el registro con el error, sin
     * tener que buscarlo a mano en la lista del documento completo.
     *
     * Se abre automático tanto en el camino más común (Escenario A de
     * recibirBundleDeVerItemTransaction — Área 3 vacía, carga directa) como
     * cuando Área 3 tiene trabajo pendiente: en ese caso el documento en
     * Edición pasa a Espera y el de la auditoría entra en Edición (ver
     * B13_NavigationManager.cargarNuevoYPasarEdicionAEspera()), así que en
     * todos los casos el documento con el error termina cargado en Área 3 y
     * tiene sentido aterrizar directo en el ítem.
     */
    public void cargarDocumentoDesdeAuditoria(String numeroDocumento, String numeroItem) {
        if (numeroDocumento == null || numeroDocumento.isEmpty()) return;
        itemPendienteDeAuditoria_String = numeroItem;
        Bundle bundle = new Bundle();
        bundle.putString("keyDocumentNumber", numeroDocumento);
        bundle.putBoolean("fromVerItemTransaccion", true);
        recibirBundleDeVerItemTransaction(bundle);
    }

    /**
     * Consume (una sola vez) el ítem pendiente dejado por
     * cargarDocumentoDesdeAuditoria(documento, item) y, si lo encuentra ya
     * cargado en listaDocumento_ArrayLTT, abre su detalle automáticamente.
     *
     * Público porque B13_NavigationManager.cargarNuevoYPasarEdicionAEspera()
     * también la llama (Área 3 con trabajo pendiente) — ahí el documento
     * también termina cargado en Área 3, así que corresponde abrir el ítem.
     */
    public void abrirItemPendienteDeAuditoriaSiExiste() {
        if (itemPendienteDeAuditoria_String == null || itemPendienteDeAuditoria_String.isEmpty()) {
            return;
        }
        String itemBuscado = itemPendienteDeAuditoria_String;
        itemPendienteDeAuditoria_String = null; // se usa una sola vez

        if (listaDocumento_ArrayLTT == null) return;
        for (A3_2_TipoTransaccionesGetsYSets item : listaDocumento_ArrayLTT) {
            if (itemBuscado.equals(item.tipoT_2DocumentItems_String)) {
                mostrarCamposItem(item);
                return;
            }
        }
    }

    /**
     * Actualiza el badge numérico (tipo WhatsApp) del botón ✔️ de Auditoría
     * de Clasificación con la cantidad actual de transacciones desalineadas
     * — para que el usuario vea de un vistazo que hay algo pendiente, sin
     * tener que abrir el diálogo. Se llama al crear la vista, cada vez que
     * el fragmento vuelve a primer plano (onResume) y justo después de
     * guardar una corrección (ver B12_DocumentPersistence.guardarModificacion()).
     *
     * Crea su propia instancia de A22_QueryManager (igual que hace
     * A11_AuditoriaClasificacionDialogo) en vez de depender de
     * a22QueryManager, porque este método se llama antes de que ese campo
     * quede inicializado en onCreateView().
     */
    /**
     * Actualiza el badge numérico (tipo WhatsApp) del botón 💾 de caché con
     * cuántas de las 4 áreas (Crear, Plantilla, Editar, En Espera) tienen
     * ahora mismo un backup guardado — pendiente de restaurar o de terminar
     * — para que el usuario vea de un vistazo si hay trabajo suelto, sin
     * tener que abrir el visor. Se llama al crear la vista, en onResume(),
     * justo después de guardar/eliminar un backup en este mismo fragmento
     * (hacerBackupSilencioso(), hacerBackupSilenciosoCanalD(),
     * eliminarBackups()) y al cerrar el diálogo A9_VisorTablasDialogo (ver
     * su onDismiss()), que es donde viven "Enviar a área 3" y "Borrar
     * backup" — así queda cubierta cualquier acción que cambie la caché,
     * sin tener que enganchar cada botón suyo uno por uno.
     */
    public void actualizarBadgeCache() {
        if (cacheBackupBadge_XTv == null || getContext() == null) return;
        int cantidad = A5_CacheManager.contarAreasConCache(getContext());
        A99_MetodosVarios.actualizarBadgeNumerico(cacheBackupBadge_XTv, cantidad);
    }

    public void actualizarBadgeAuditoria() {
        if (auditoriaClasificacionBadge_XTv == null || getContext() == null) return;
        int cantidad = new A22_QueryManager(getContext())
                .queryTransaccionesDesalineadas().size();
        A99_MetodosVarios.actualizarBadgeNumerico(auditoriaClasificacionBadge_XTv, cantidad);
    }

    // En cualquier método de F1_CrudDocumento donde quieras cerrar F3_2_VerItemTransaccion
    /** Si hay una consulta F3_2 viva, la pone por encima de F1 y devuelve true. */
    private boolean traerConsultaAlFrente() {
        if (getActivity() == null) return false;
        for (Fragment f : getActivity().getSupportFragmentManager().getFragments()) {
            if (f instanceof F3_2_VerItemTransaccion && f.isAdded() && f.getView() != null) {
                View vista = f.getView();
                vista.bringToFront();
                if (vista.getParent() instanceof View) ((View) vista.getParent()).invalidate();
                return true;
            }
        }
        return false;
    }

    public void cerrarVerItemTransaccion() {
        // ⭐ (11-nov) ya NO se borra aquí consultaAbiertaEnSesion: este método también corre al
        // salir por el menú lateral (el campo de búsqueda se vacía al reconstruir la pantalla y su
        // TextWatcher llama aquí), y eso impedía reabrir la consulta al volver. La marca se borra
        // solo en acciones del usuario: ✕, atrás, elegir un documento, o vaciar el campo a mano o
        // con el ↻ mientras F1 está en pantalla (CrudOptionsUnit).
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().popBackStack();
        }
    }

    public void verTransaccionesPorCuentaConSpinner() {

        try {

            String accountToQuery = consultaPorCuentaYFechaEnOtroFragment_XSp.getSelectedItem().toString();

            Fragment fragment = new F3_2_VerItemTransaccion();

            Bundle bundle = new Bundle();
            bundle.putString("keyAccount", accountToQuery);
            fragment.setArguments(bundle);

            getActivity().getSupportFragmentManager().beginTransaction().
                    replace(R.id.contenedor_fragments_f0_Xf,
                            fragment).commit();
        } catch (Exception e) {
            A1BASES.A47_Aviso.makeText(getActivity(), "No se puede ver la vista", Toast.LENGTH_SHORT).show();
        }
    }

    public void seeAccountsDialogFragment(Boolean decision) {
        try {
            // ✅ CAMBIO CRÍTICO: usar getParentFragmentManager()
            F2_Cuentas f21_cuentas = (F2_Cuentas) getParentFragmentManager().findFragmentByTag("F21_CUENTAS");

            if (decision) {
                if (f21_cuentas == null) {
                    f21_cuentas = new F2_Cuentas();
                    // ✅ CAMBIO CRÍTICO: usar getParentFragmentManager()
                    f21_cuentas.show(getParentFragmentManager(), "F21_CUENTAS");
                }
                seeAccountsXChB.setChecked(false);
            } else {
                if (f21_cuentas != null) {
                    f21_cuentas.dismiss();
                }
            }
        } catch (Exception e) {
            A1BASES.A47_Aviso.makeText(getActivity(), "Error al mostrar vista", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    public static void showSnackbar(View view, String message, int durationMillis,
                                    int backgroundColor, int textColor,
                                    int anchorView, String actionText,
                                    Integer actionColor, View.OnClickListener actionListener) {
        Snackbar snackbar = Snackbar.make(view, message, Snackbar.LENGTH_INDEFINITE);

        // Personalizar colores
        snackbar.setBackgroundTint(backgroundColor);
        snackbar.setTextColor(textColor);

        // Configurar vista ancla si se proporciona
        if (anchorView != 0) {
            snackbar.setAnchorView(anchorView);
        }

        // Configurar acción si se proporciona
        if (actionText != null && actionListener != null) {
            snackbar.setAction(actionText, actionListener);
            if (actionColor != null) {
                snackbar.setActionTextColor(actionColor);
            }
        }

        // Mostrar Snackbar
        snackbar.show();

        // Programar el cierre después del tiempo definido
        new Handler().postDelayed(snackbar::dismiss, durationMillis);
    }

    public void limpiarInformacionTemplateUpdateAlDisminuirCaracteres(int largo) {
        listaDocumento_ArrayLTT.clear();
        if (conexionListDocumentForGeneralWithListView_Adaptador1_TipoT != null) {
            listaDocumento_XLv.setAdapter(conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);
            conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        }
    }

    public String deleteCsvBackupsCRUD(int opcion) {
        int areaId = A5_CacheManager.radioButtonToAreaId(
                opcion,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        A5_CacheManager.eliminar(getContext(), areaId);
        return "cache_eliminado_area_" + areaId; // retorno informativo (compatible con usos anteriores)
    }

    public void aplicarEncabezadoAVistas(A5_CacheManager.Encabezado enc) {
        // Restauración de CheckBoxes
        assignedOtherDateInCreateNew_XChB.setChecked("true".equals(enc.campo_0_otraFechaChb));
        assignedDateInTemplate_XChB.setChecked("true".equals(enc.campo_4_fechaChbTemplate));
        assignedOtherDateInUpdate_XChB.setChecked("true".equals(enc.campo_9_otraFechaUpChb));

        // Restauración de TextViews y AutoCompletes
        otherDateInCreateNew_XTv.setText(enc.campo_1_otraFechaTv);
        // ⭐ CORRECCIÓN (8-nov): el texto guarda la fecha AAAAMMDD; sin esto, al guardar un borrador
        // restaurado con "otra fecha" la variable que usa assignDocumentDate() quedaba en null.
        try {
            String otraFecha = enc.campo_1_otraFechaTv == null ? "" : enc.campo_1_otraFechaTv.trim();
            otherDateAssignedInCreateNew_Int = otraFecha.isEmpty() ? null : Integer.valueOf(otraFecha);
        } catch (NumberFormatException e) {
            otherDateAssignedInCreateNew_Int = null;
            otherDateInCreateNew_XTv.setText("");
        }
        descripcionABuscarEnPlantilla_XAtv.setText(enc.campo_2_descPlantilla);
        dateInUpdate_XTv.setText(enc.campo_3_fechaUpdate);
        consecutivoNuevoDocEnPLantilla_XTv.setText(enc.campo_5_numDocPlantilla);
        dateInTemplate_XTv.setText(enc.campo_6_fechaTemplate);
        documentoYFechaInicialBaseDeLaPLantilla_XTv.setText(enc.campo_7_docFechaBase);
        // ⭐ CAMBIO (1-oct, reportado por Jorge): campo_8_docBuscarEditar YA NO se restaura aquí
        // a ciegas — ver restoreBackups(), que ahora solo lo restaura cuando de verdad hay un
        // documento cargado (listaDocumento_ArrayLTT no vacía tras el paso 3), y si no, lo deja
        // vacío. Antes, este setText() ponía en el cuadro de búsqueda "Editar Doc. #" un número
        // de una sesión vieja (ej. "278", de cuando ese era el último documento) cada vez que se
        // restauraba esta área, aunque no hubiera ningún documento real detrás — Jorge lo
        // reportó como "número anormal... no se ha consultado este documento". Se mueve la
        // decisión a restoreBackups() porque ahí sí se sabe si hay contenido real o no.
        changeOfDateInUpdate_XTv.setText(enc.campo_10_cambioFechaUp);

        // Restauración de Spinners — cuentaConciliacion_XSp (campo_11_cuentaConcilia) se
        // restaura en restoreBackups(), no aquí, porque después de elegirla hay que forzar el
        // recálculo de Saldo/Dif (ver comentario allá — mismo criterio ya usado con
        // campo_8_docBuscarEditar).

        // Restauración de EditTexts
        inputPhysicalVsAccounting_XEt.setText(enc.campo_12_fisico);
        valor_XEt.setText(enc.campo_13_valor);
        descripcion_XAtv.setText(enc.campo_14_descripcion);

        // Cuentas y Signos
    }

    public void actualizarListView() {

        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT =
                new D_F1_AdaptadorCrudDocumento(getActivity(), listaDocumento_ArrayLTT, null);

        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        listaDocumento_XLv.setAdapter(conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);

    }


    public void actualizarTotales() {
        sumarItemListaDocumento();
        actualizarSumasListado();
        controlACeroTotales_XTv.setText(A1BASES.A54_Dinero.texto($netoT));
    }

    public void procesarActualizacionCompleta() {
        recalcularLineaConciliacion(false); // ⭐ (8-dic) p. ej. tras borrar o modificar una línea
        digitarFisicoVsSaldoConciliacion();
        actualizarTotales();
        actualizarListView();
    }

    // ⭐ NUEVO — fix (28-sep): extraído de realizarOperacionesPostSeleccion() para poder reusar
    // exactamente la misma generación del backup CSV completo (local + Drive,
    // "121_BackupTodasLasTransaccionesCrud...") desde el botón standalone de eliminar documento
    // (ver UpdateDeleteUnit.setupDeleteDocumentButton()), que hasta ahora no la generaba — ese
    // botón vive fuera del flujo del botón GUARDAR/ExecuteButtonsUnit, el único punto que
    // llamaba a este código. Deliberadamente NO incluye dynamicQueryLastDocument() (eso solo
    // prepara documentoRecibido_Resultado_String para el TextView de "último documento" que
    // actualiza realizarOperacionesPostSeleccion() más abajo — el botón de eliminar no usa ese
    // TextView y ya hace su propio refresco de pantalla).
    public void generarBackupCsvTransaccionesCrud() {
        // ⭐ CAMBIO (21-nov, Jorge, paso 3 respaldos): se retiró el CSV 121; queda solo la copia
        // completa de la base en segundo plano (retención por generaciones, local y Drive).
        A1BASES.A32_Respaldos.respaldoAutomatico(requireContext(), "documento guardado o borrado");
    }

    public void realizarOperacionesPostSeleccion(Object selectedRadioButtonId) {

        dynamicQueryLastDocument();

        // Código comun después de que se pase la validación
        generarBackupCsvTransaccionesCrud();

        clearViewsValuesForInitializeCRUD();
        listaDocumento_ArrayLTT.clear();
        deleteCsvBackupsCRUD((Integer) selectedRadioButtonId);

        numeroConsecutivoDocEnEdicion_XTv.setText(String.format("%04d", Integer.parseInt(documentoRecibido_Resultado_String)));

        A1BASES.A47_Aviso.makeText(getActivity(), "Backup local, en Drive y documento actualizado", Toast.LENGTH_SHORT).show();

    }

    /**
     * ⭐ NUEVO (15-nov, plantillas P1): carga en el área Template los ítems del modelo vigente de
     * una plantilla nueva: cuentas, signos, últimos valores y el concepto de cada ítem como
     * descripción (al guardar se le agrega el periodo, ver B12.assignDocumentDate).
     */
    public void cargarPlantillaNueva(A1BASES.A27_Plantillas.Plantilla plantilla) {
        try {
            dynamicQuerySumByAccountAcordingToArgument();
            dynamicQueryByAllAccountAz();
            ArrayList<A3_2_TipoTransaccionesGetsYSets> items =
                    A1BASES.A27_Plantillas.itemsComoDocumento(getContext(), plantilla.id);
            if (items.isEmpty()) {
                A1BASES.A47_Aviso.makeText(getActivity(), "La plantilla no tiene ítems", Toast.LENGTH_SHORT).show();
                return;
            }
            documentoCargadoParaEdicion = false;
            movimientosOriginalesDocumento_HashMap.clear();
            documentoYFechaInicialBaseDeLaPLantilla_XTv.setText("  " +
                    A1BASES.A27_Plantillas.textoPeriodicidad(plantilla.periodicidad) + " · " +
                    items.size() + " ítems" + (plantilla.ultimoUso > 0
                    ? " · usada " + A1BASES.A27_Plantillas.fechaCorta(plantilla.ultimoUso) : ""));
            listaDocumento_ArrayLTT = items;
            conexionListDocumentForGeneralWithListView_Adaptador1_TipoT =
                    new D_F1_AdaptadorCrudDocumento(getActivity(), listaDocumento_ArrayLTT, null);
            listaDocumento_XLv.setAdapter(conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);
            consecutivoItemRegistro_XTv.setText("Item:" + "\n" + items.size() + "/" + items.size());
            sumarItemListaDocumento();
            aplicarPeriodoPlantillaEnLista(); // si la fecha ya estaba elegida
        } catch (Exception e) {
            Log.e("DocumentLoad", "Error al cargar la plantilla", e);
            A1BASES.A47_Aviso.makeText(getActivity(), "Error al cargar la plantilla", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * ⭐ NUEVO (15-nov, Jorge): con una plantilla nueva cargada y la fecha ya elegida, cada
     * descripción de la lista muestra el periodo de una vez ("Aseo · Q2 nov 2026"); si la fecha
     * cambia, el periodo se reemplaza.
     */
    public void aplicarPeriodoPlantillaEnLista() {
        if (dateTemplateAssignedInCaledarView_Int <= 0 || listaDocumento_ArrayLTT == null) return;
        A1BASES.A27_Plantillas.Plantilla plantilla = A1BASES.A27_Plantillas.buscarPorNombre(
                getContext(), descripcionABuscarEnPlantilla_XAtv.getText().toString());
        if (plantilla == null) return;
        String periodo = A1BASES.A27_Plantillas.periodo(plantilla.periodicidad,
                dateTemplateAssignedInCaledarView_Int);
        for (A3_2_TipoTransaccionesGetsYSets item : listaDocumento_ArrayLTT) {
            item.tipoTset_6DescripcionMetodoEnA5(
                    A1BASES.A27_Plantillas.conPeriodo(item.tipoT_6Description_String, periodo));
        }
        if (conexionListDocumentForGeneralWithListView_Adaptador1_TipoT != null) {
            conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        }
    }

    public void colocarDocConsultadoEnListaItemDoc() {


        try {
            String leeDocODescricionABuscar_String = null;
            descripcionABuscarEnPlantilla_String = descripcionABuscarEnPlantilla_XAtv.getText().toString();

            dynamicQuerySumByAccountAcordingToArgument();
            dynamicQueryByAllAccountAz();

            if (!descripcionABuscarEnPlantilla_String.equals("")) {
                leeDocODescricionABuscar_String = leeDocODescricionRecibido_String;
            } else if (!documentoABuscarParaEditar_XATv.getText().toString().equals("")) {
                leeDocODescricionABuscar_String = documentoABuscarParaEditar_XATv.getText().toString();
            }

            dynamicQueryTransactionOneDocument(leeDocODescricionABuscar_String);
            dynamicQuerySumByAccountAcordingToArgument();
            dynamicQueryByAllAccountAz();

            if (transaccionesUnDocumento_ArrayListTT_Result.size() > 0) {

                // === NUEVO: Detectar si estamos en modo edición ===
                if (!documentoABuscarParaEditar_XATv.getText().toString().equals("")) {
                    documentoCargadoParaEdicion = true;
                    documentoEnEdicion_ID = leeDocODescricionABuscar_String;
                    fisicoTocadoEnEdicion = false; // ⭐ (20-dic) ver B12.recalcularLineaConciliacion

                    // === CALCULAR MOVIMIENTOS ORIGINALES POR CUENTA ===
                    calcularMovimientosOriginalesDelDocumento();
                } else {
                    documentoCargadoParaEdicion = false;
                    movimientosOriginalesDocumento_HashMap.clear();
                }

                // ... resto del código original ...

                A3_2_TipoTransaccionesGetsYSets encabezado = (A3_2_TipoTransaccionesGetsYSets)
                        transaccionesUnDocumento_ArrayListTT_Result.get(0);
                documentoYFechaInicialBaseDeLaPLantilla_XTv.setText("  No. " + encabezado.tipoTget_1DocumentoMetodoEnA5() + " de " +
                        encabezado.tipoT_8DateOfDocument_Integer);

                A3_2_TipoTransaccionesGetsYSets encabezado2 = (A3_2_TipoTransaccionesGetsYSets)
                        transaccionesUnDocumento_ArrayListTT_Result.get(0);
                dateInUpdate_XTv.setText("" + transaccionesUnDocumento_ArrayListTT_Result.get(0).
                        tipoTget_8FechaInicialMetodoEnA5());

                fechayHoraTransacciones_String = encabezado2.tipoTget_7FechaYHoraMetodoEnA5();

                listaDocumento_ArrayLTT = (ArrayList<A3_2_TipoTransaccionesGetsYSets>) transaccionesUnDocumento_ArrayListTT_Result;

                final D_F1_AdaptadorCrudDocumento conexionListDocumentForGeneralWithListView_Adaptador1_TipoT = new D_F1_AdaptadorCrudDocumento(getActivity(),
                        listaDocumento_ArrayLTT, null);
                conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
                listaDocumento_XLv.setAdapter(conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);

                if (listaDocumento_ArrayLTT.size() > 0) {
                    consecutivoItemRegistro_XTv.setText("Item:" + "\n" + (listaDocumento_ArrayLTT.size() + "/" +
                            listaDocumento_ArrayLTT.size()));
                } else if (listaDocumento_ArrayLTT.size() == 0) {
                    consecutivoItemRegistro_XTv.setText("0/0");
                }

                sumarItemListaDocumento();
            }

        } catch (Exception e) {
            Log.e("DocumentLoad", "Error loading document into list", e);
            A1BASES.A47_Aviso.makeText(getActivity(),
                    "Error al cargar el documento", Toast.LENGTH_SHORT).show();
        }
    }

    //metodos para sumas
    public void actualizarSumasListado() {
        sumarItemListaDocumento();
        sumaPositivos_XTv.setText("Suma +" + "\n" + A1BASES.A54_Dinero.texto($mTP));
        sumaNegativos_XTv.setText("Suma -" + "\n" + A1BASES.A54_Dinero.texto($mTN));
        controlACeroTotales_XTv.setText("Dif." + "\n" + A1BASES.A54_Dinero.texto($netoT));
        $quedaPorRegistrar = $sAc - $valorAc - ($mTP - $mCP) + ($mTN * (-1) - $mCN * (-1));
    }

    // ANTES — borrar todo el cuerpo del método, dejar solo esto:
    public void sumarItemListaDocumento() {
        try {
            String cuentaAConciliar = (cuentaConciliacion_XSp.getAdapter() != null
                    && cuentaConciliacion_XSp.getAdapter().getCount() > 0
                    && cuentaConciliacion_XSp.getSelectedItem() != null)
                    ? cuentaConciliacion_XSp.getSelectedItem().toString() : "";

            sumasActuales = calculator.sumarItems(listaDocumento_ArrayLTT, cuentaAConciliar);

            // Copiar resultados a los camp os que el resto del código lee directamente
            $mTP = sumasActuales.mTP;
            $mTN = sumasActuales.mTN;
            $mCP = sumasActuales.mCP;
            $mCN = sumasActuales.mCN;
            $netoT        = sumasActuales.netoT;
            $netoMC       = sumasActuales.netoMC;
            $netoMTSinMC  = sumasActuales.netoMTSinMC;
            $netoTSinCaja = sumasActuales.netoTSinCaja;
        } catch (Exception e) {
            Log.e("F1", "Error en sumarItemListaDocumento", e);
        }
        calcularSaldosTrasItems(); // ⭐ (16-nov) saldo por renglón junto al valor
    }

    /** ⭐ NUEVO (16-nov, Jorge): saldo de la cuenta después de cada renglón de la lista. */
    public static Integer[] saldosTrasItem = null;
    /** ⭐ (16-nov, Jorge): true si ese saldo queda contrario a la naturaleza de la cuenta. */
    public static boolean[] saldoContrarioTrasItem = null;

    /**
     * Saldo de la cuenta en la base + los movimientos de esa cuenta en el documento hasta ese
     * renglón (acumulado si la cuenta se repite). En Edición, el saldo de partida descuenta los
     * movimientos originales del documento (misma regla que Saldo 1 de la lista de revisión).
     * Una consulta por cuenta distinta.
     */
    public void calcularSaldosTrasItems() {
        try {
            actualizarColorDif();
            if (listaDocumento_ArrayLTT == null || listaDocumento_ArrayLTT.isEmpty() || a22QueryManager == null) {
                saldosTrasItem = null;
                saldoContrarioTrasItem = null;
                return;
            }
            if (currentRadioButtonId == R.id.updateDelete_XRb
                    && (!documentoCargadoParaEdicion || movimientosOriginalesDocumento_HashMap.isEmpty())) {
                asegurarAjusteDeSaldosEnEdicion();
            }
            boolean enEdicion = currentRadioButtonId == R.id.updateDelete_XRb && documentoCargadoParaEdicion;
            java.util.HashMap<String, Integer> acumulado = new java.util.HashMap<>();
            java.util.HashMap<String, String> naturalezas = new java.util.HashMap<>();
            Integer[] resultado = new Integer[listaDocumento_ArrayLTT.size()];
            boolean[] contrario = new boolean[listaDocumento_ArrayLTT.size()];
            for (int i = 0; i < listaDocumento_ArrayLTT.size(); i++) {
                A3_2_TipoTransaccionesGetsYSets item = listaDocumento_ArrayLTT.get(i);
                String cuenta = item.tipoT_3Accout_String;
                if (cuenta == null || cuenta.trim().isEmpty() || item.tipoT_5Value_Integer == null
                        || item.esFilaSubtotal()) {
                    continue;
                }
                Integer saldo = acumulado.get(cuenta);
                if (saldo == null) {
                    A23_QueryResult<Void> suma = a22QueryManager.querySumTransactionsByAccount(cuenta);
                    saldo = suma == null ? 0 : suma.getSuma();
                    if (enEdicion && movimientosOriginalesDocumento_HashMap.containsKey(cuenta)) {
                        saldo -= movimientosOriginalesDocumento_HashMap.get(cuenta);
                    }
                }
                saldo += item.tipoT_5Value_Integer;
                acumulado.put(cuenta, saldo);
                resultado[i] = saldo;
                // Contrario a la naturaleza: deudora con saldo negativo o acreedora con positivo
                // (mismo criterio que la depuración de saldos contrarios de renta).
                if (!naturalezas.containsKey(cuenta)) naturalezas.put(cuenta, naturalezaDeCuenta(cuenta));
                String naturaleza = naturalezas.get(cuenta);
                contrario[i] = ("DEUDORA".equals(naturaleza) && saldo < 0)
                        || ("ACREEDORA".equals(naturaleza) && saldo > 0);
            }
            saldosTrasItem = resultado;
            saldoContrarioTrasItem = contrario;
            if (conexionListDocumentForGeneralWithListView_Adaptador1_TipoT != null) {
                conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
            }
        } catch (Exception e) {
            saldosTrasItem = null;
            saldoContrarioTrasItem = null;
            Log.e("F1", "Error en calcularSaldosTrasItems", e);
        }
    }

    /** Naturaleza normal (DEUDORA / ACREEDORA) del tipo de la cuenta; null si no se sabe. */
    private String naturalezaDeCuenta(String cuenta) {
        if (ayudante_Class == null) return null;
        android.database.sqlite.SQLiteDatabase db = ayudante_Class.getReadableDatabase();
        try (android.database.Cursor c = db.rawQuery("SELECT tc.naturaleza_normal FROM cuentas cu " +
                "JOIN tipo_cuenta tc ON tc.tipo_cuenta_id = cu.tipo_cuenta_id WHERE cu.Cuenta = ?",
                new String[]{cuenta})) {
            return c.moveToFirst() ? c.getString(0) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * ⭐ NUEVO (16-nov, Jorge): Dif. se pone verde cuando hay ítems y el documento no cuadra,
     * sugiriendo tocarla: el toque lleva el valor de la diferencia al campo Valor.
     */
    public void actualizarColorDif() {
        if (controlACeroTotales_XTv == null) return;
        boolean hayDiferencia = listaDocumento_ArrayLTT != null && !listaDocumento_ArrayLTT.isEmpty()
                && $netoT != null && $netoT != 0;
        controlACeroTotales_XTv.setBackgroundResource(hayDiferencia ? R.drawable.bg_suma_verde : R.drawable.bg_suma);
        controlACeroTotales_XTv.setTextColor(Color.parseColor(hayDiferencia ? "#1F3FA6" : "#FAFAFD"));
    }



    //methods clear
    public void clearViewValuesAreaRecords() {
        cancelarModoModificacionSiActivo(); // ⭐ (14-nov) la escobita también cancela la modificación
        valor_XEt.setText("");
        descripcion_XAtv.setText("");
        signo_XSp.setSelection(0);
        cuenta_XAtv.setText("");
        cuenta_XSp.setSelection(0);
    }

    public void clearViewsValuesForInitializeCRUD() {
        cancelarModoModificacionSiActivo(); // ⭐ (14-nov) limpiar/guardar/cambiar área cierran el modo
        descartarDeshacer();
        // Create new area
        estadoChBOtraFechaInicialEnAdicionar_String = null;
        assignedOtherDateInCreateNew_XChB.setChecked(false);
        otherDateInCreateNew_XTv.setText("");
        // Template area
        descripcionABuscarEnPlantilla_XAtv.setText("");
        assignedDateInTemplate_XChB.setChecked(false);
        dateInTemplate_XTv.setText("");
        documentoYFechaInicialBaseDeLaPLantilla_XTv.setText("");
        // Update/delete area
        dateInUpdate_XTv.setText("");
        documentoABuscarParaEditar_XATv.setText("");
        assignedOtherDateInUpdate_XChB.setChecked(false);
        changeOfDateInUpdate_XTv.setText("");
        // Common fields
        cuentaConciliacion_XSp.setSelection(0);
        saldoCuentaAconciliar_XTv.setText("");
        inputPhysicalVsAccounting_XEt.setText("");
        diferenciaAConciliar_XTv.setText("");
        consecutivoItemRegistro_XTv.setText("");
        clearViewValuesAreaRecords();
        sumaPositivos_XTv.setText("");
        sumaNegativos_XTv.setText("");
        controlACeroTotales_XTv.setText("");
        try {
            ordenAzZaPorCuentaConciliacion(ascending_Boolean);
        } catch (Exception e) {
            Log.e("UIState", "Error ordering accounts on clear", e);
        }
        ocultarTeclado();
    }

    public void clearArrayListsCRUD() {
        listaDocumento_ArrayLTT.clear();

        // itemsListaBackup_ArrayListTipoT puede ser null si nunca se inicializó
        if (itemsListaBackup_ArrayListTipoT != null) {
            itemsListaBackup_ArrayListTipoT.clear();
        }

        // Refresh adapter and ListView after clearing
        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT =
                new D_F1_AdaptadorCrudDocumento(getActivity(), listaDocumento_ArrayLTT, null);
        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        listaDocumento_XLv.setAdapter(conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);

        cuentasConciliablesDeItemsLista_ArrayList.clear();
    }

    //metodos read bases de datos
    private void ordenAzZaPorCuentaConciliacion(boolean asc) {
        // ⭐ FIX (1-nov): dynamicQueryNameAzAllAccount() llama aquí antes de que exista la lista
        // de cuentas conciliables (aún null) → NullPointerException capturada y registrada como
        // "Error ordering accounts list". Sin lista o sin adaptador no hay nada que ordenar.
        if (cuentasConciliablesAZ_List == null || adaptadorCuentasConciliables == null) {
            return;
        }
        try {
            if (asc) {
                Collections.sort(cuentasConciliablesAZ_List, (o1, o2) -> o1.compareTo(o2));
            } else {
                Collections.sort(accountAllAz_List, (o1, o2) -> o1.compareTo(o2));
            }
            adaptadorCuentasConciliables.notifyDataSetChanged();
        } catch (Exception e) {
            Log.e("UIState", "Error ordering accounts list", e);
        }
    }

    public void numerarDocumentoConsecutivo() {
        dynamicQueryLastDocument();

        if (documentoRecibido_Resultado_String != null) {
            ultimoDocumentoEnLaTabla = documentoRecibido_Resultado_String;
        } else {
            ultimoDocumentoEnLaTabla = "0";
            A1BASES.A47_Aviso.makeText(getActivity(), "No hay registros", Toast.LENGTH_LONG).show();
        }

        nuevoNumeroDocEnAdicionar_String =
                calculator.siguienteNumeroDoc(ultimoDocumentoEnLaTabla);

        numeroConsecutivoDoc_XTv.setText(nuevoNumeroDocEnAdicionar_String);
        consecutivoNuevoDocEnPLantilla_XTv.setText(nuevoNumeroDocEnAdicionar_String);
    }

    //renumera los items de lista documento
    public void renumerarItemsListaDocumento() {
        calculator.renumerarItems(listaDocumento_ArrayLTT);

        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT =
                new D_F1_AdaptadorCrudDocumento(getActivity(), listaDocumento_ArrayLTT, null);
        conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        listaDocumento_XLv.setAdapter(
                conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);

        if (listaDocumento_ArrayLTT.size() > 0) {
            consecutivoItemRegistro_XTv.setText("Item:\n" +
                    listaDocumento_ArrayLTT.size() + "/" + listaDocumento_ArrayLTT.size());
        } else {
            consecutivoItemRegistro_XTv.setText("0/0");
        }
    }

    @Override
    public void onResultadoConfirmado(String resultado) {
        if (campoActivo != null) {
            campoActivo.setText(A1BASES.A54_Dinero.deCalculadora(resultado)); // ⭐ v48
        }
    }

    @FunctionalInterface
    public interface BooleanSupplier {
        boolean get();
    }

    // Matriz que combina opciones, validaciones y mensajes
    private final Object[][] matrizValidaciones = new Object[][]{
            {R.id.create_XRb, (BooleanSupplier) () -> listaDocumento_ArrayLTT.size() == 0, "No hay registros en el Documento"},
            {R.id.create_XRb, (BooleanSupplier) () -> $netoT != 0, "El documento está descuadrado"},

            {R.id.template_XRb, (BooleanSupplier) () -> listaDocumento_ArrayLTT.size() == 0, "No hay registros en el Documento"},
            {R.id.template_XRb, (BooleanSupplier) () -> $netoT != 0, "El documento está descuadrado"},
            {R.id.template_XRb, (BooleanSupplier) () -> descripcionABuscarEnPlantilla_XAtv.getText().toString().isEmpty(), "Debe consultar un tipo de plantilla"},
            {R.id.template_XRb, (BooleanSupplier) () -> dateInTemplate_XTv.getText().toString().isEmpty(), "Debe asignar una fecha"},

            {R.id.updateDelete_XRb, (BooleanSupplier) () -> listaDocumento_ArrayLTT.size() == 0, "No hay registros en el Documento"},
            {R.id.updateDelete_XRb, (BooleanSupplier) () -> $netoT != 0, "El documento está descuadrado"},
            {R.id.updateDelete_XRb, (BooleanSupplier) () -> documentoABuscarParaEditar_XATv.getText().toString().isEmpty(), "Debe consultar un documento"},
    };

    public String validarCampos(int opcionSeleccionada) {
        for (Object[] fila : matrizValidaciones) {
            int opcion = (int) fila[0];
            BooleanSupplier validacion = (BooleanSupplier) fila[1];
            String mensajeError = (String) fila[2];

            if (opcion == opcionSeleccionada && validacion.get()) {
                return mensajeError; // Retorna el primer mensaje de error encontrado
            }
        }
        return null; // Todas las validaciones pasan
    }

    // ⭐ CAMBIO — v12 tanda 3 (segundo fix, 29-sep): pasa de void a boolean, ver el comentario
    // completo en B12_DocumentPersistence.baseParaGuardarEnLaEnBDConListaDocumento().
    public boolean baseParaGuardarEnLaEnBDConListaDocumento(String nombreDelRadioButton) {
        return persistence.baseParaGuardarEnLaEnBDConListaDocumento(nombreDelRadioButton);
    }

    public void digitarFisicoVsSaldoConciliacion() {
        persistence.digitarFisicoVsSaldoConciliacion();
    }

    public void primerRegistroAListaDocumentoCuentaConciliable() {
        persistence.primerRegistroAListaDocumentoCuentaConciliable();
    }

    // ⭐ NUEVO (8-dic, Jorge) línea automática de "A conciliar" (ver B12.recalcularLineaConciliacion)
    private final android.os.Handler manejadorConciliacion = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean recalculoConciliacionPendiente = false;
    /** ⭐ (20-dic, Jorge) en Editar: el usuario escribió el Físico en esta edición. */
    public boolean fisicoTocadoEnEdicion = false;
    public boolean cambiandoCuentaConciliacion = false; // ⭐ (8-dic) vaciado del Físico por cambio de cuenta
    private final Runnable recalculoConciliacionDiferido = () -> {
        recalculoConciliacionPendiente = false;
        if (isAdded() && persistence != null) persistence.recalcularLineaConciliacion(true);
    };

    public void recalcularLineaConciliacion(boolean borrarSiFisicoVacio) {
        if (persistence != null) persistence.recalcularLineaConciliacion(borrarSiFisicoVacio);
    }

    /** Mientras se escribe el Físico: espera una pausa corta y recalcula la misma línea. */
    public void programarRecalculoConciliacion() {
        manejadorConciliacion.removeCallbacks(recalculoConciliacionDiferido);
        recalculoConciliacionPendiente = true;
        manejadorConciliacion.postDelayed(recalculoConciliacionDiferido, 600);
    }

    /** Antes de Guardar o al terminar de escribir: aplica ya el recálculo pendiente. */
    public void recalcularConciliacionPendiente() {
        if (recalculoConciliacionPendiente) { // (sin hasCallbacks: minSdk 27)
            manejadorConciliacion.removeCallbacks(recalculoConciliacionDiferido);
            recalculoConciliacionPendiente = false;
            recalcularLineaConciliacion(true);
        }
    }

    public void losDemasRegistrosAListaDocumento() {
        persistence.losDemasRegistrosAListaDocumento();
    }

    // ⭐ NUEVO — v16 (1-oct): ver el comentario de clase en
    // B12_DocumentPersistence.confirmarRegistroAlElegirSigno().
    public void confirmarRegistroAlElegirSigno() {
        persistence.confirmarRegistroAlElegirSigno();
    }

    private void guardarModificacion() {
        persistence.guardarModificacion();
    }


    //metodos de instalacion de la aplicacion
    public void crearCarpetaDeLaAppBalance() {
        pedirPermisoAlDispositivo();
        File folder = new File(
                Environment.getExternalStorageDirectory() + File.separator + BALANCE_FOLDER);
        if (!folder.exists()) {
            folder.mkdirs();
        }
    }

    public void insertarCuentaVacia() {
        //Asigna la cuenta a buscar en la consulta de transacciones por cuenta

        A23_QueryResult<String> cuentas = a22QueryManager.queryAzAllAccounts();
        accountAllAz_List = cuentas.getDatos();

        adaptadorCuentaVaciaParaIniciar_ArrayAdapter = new ArrayAdapter<String>(getActivity(), android.R.layout.simple_list_item_1,
                accountAllAz_List);
        adaptadorCuentaVaciaParaIniciar_ArrayAdapter.notifyDataSetChanged();

        if (accountAllAz_List.isEmpty()) {

            try {

                sqliteDatabase_Abstracta = ayudante_Class.getWritableDatabase();


                // ⭐ CAMBIO — v11 tanda 3 (parte D): "cuentas" pierde Grupo1/Grupo2 (ver
                // A1_1_AyudanteBD, migración v13) — se quitan de esta cuenta placeholder de
                // seguridad (usada solo cuando la lista de cuentas está vacía).
                sqliteDatabase_Abstracta.execSQL("INSERT INTO " + "cuentas" + "(Item, Cuenta, Fecha ) " +
                        "VALUES ('0','','27/12/2020')");
            } catch (Exception e) {

            }

        } else {

            return;
        }
    }

    //metodos especiales

    // ⭐ REDISEÑO (14-nov, Jorge): el botón flotante "GUARDAR CAMBIOS" se reemplaza por una
    // señal más sencilla y una fila con "💾 Guardar ítem" y "✕", visible solo durante la
    // modificación. El nombre animarBotonModificar() se conserva porque lo llaman varios puntos.
    public void animarBotonModificar() {
        actualizarUIModificacion();
    }

    /** Muestra u oculta la señal de "modificando ítem" según enModoModificacion. */
    public void actualizarUIModificacion() {
        if (fabModificar != null) fabModificar.setVisibility(View.GONE); // ya no se usa
        View raiz = getView();
        if (raiz == null) return;
        View fila = raiz.findViewById(R.id.filaModificacion_XLL);
        View bloque = raiz.findViewById(R.id.areaConciliacionYRegistro_XGl);
        if (fila != null) fila.setVisibility(enModoModificacion ? View.VISIBLE : View.GONE);
        ajustarAltoListaRegistros(); // ⭐ (16-nov) la fila de modificación cambia el espacio
        if (bloque != null) {
            bloque.setBackgroundResource(enModoModificacion
                    ? R.drawable.bg_registro_marco_modificacion : R.drawable.bg_registro_marco);
        }
        if (consecutivoItemRegistro_XTv != null) {
            if (enModoModificacion) {
                String item = consecutivoRegistroAModificar_StringStatic == null
                        ? "" : consecutivoRegistroAModificar_StringStatic;
                consecutivoItemRegistro_XTv.setText("Modif.\n" + item + "/" + listaDocumento_ArrayLTT.size());
                consecutivoItemRegistro_XTv.setBackgroundColor(Color.parseColor("#FF5722"));
            } else {
                consecutivoItemRegistro_XTv.setBackgroundColor(Color.parseColor("#425DF6"));
            }
        }
        if (listaDocumento_XLv != null && listaDocumento_XLv.getAdapter() instanceof android.widget.BaseAdapter) {
            ((android.widget.BaseAdapter) listaDocumento_XLv.getAdapter()).notifyDataSetChanged(); // resalta la fila
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ⭐ NUEVO (14-nov, Jorge): deshacer al eliminar o modificar un ítem del documento en pantalla.
    // Antes del cambio se copia la lista (copia profunda de cada ítem: guardarModificacion los
    // cambia en su lugar); después aparece un aviso con "Deshacer" (8 s). Vale mientras el
    // documento no se guarde, limpie ni cambie: esos eventos descartan la copia.
    // ═══════════════════════════════════════════════════════════════
    private ArrayList<A3_2_TipoTransaccionesGetsYSets> deshacerLista = null;
    private int deshacerArea = 0;

    public void guardarParaDeshacer() {
        if (listaDocumento_ArrayLTT == null) return;
        ArrayList<A3_2_TipoTransaccionesGetsYSets> copia = new ArrayList<>();
        for (A3_2_TipoTransaccionesGetsYSets t : listaDocumento_ArrayLTT) copia.add(copiarItem(t));
        deshacerLista = copia;
        deshacerArea = currentRadioButtonId;
    }

    /** Copia todos los campos públicos del ítem (incluye los de inventario y subtotal). */
    private static A3_2_TipoTransaccionesGetsYSets copiarItem(A3_2_TipoTransaccionesGetsYSets t) {
        A3_2_TipoTransaccionesGetsYSets c = new A3_2_TipoTransaccionesGetsYSets();
        for (java.lang.reflect.Field campo : A3_2_TipoTransaccionesGetsYSets.class.getFields()) {
            if (java.lang.reflect.Modifier.isStatic(campo.getModifiers())) continue;
            try {
                campo.set(c, campo.get(t));
            } catch (IllegalAccessException ignorado) {
                // campos públicos: no debería ocurrir
            }
        }
        return c;
    }

    public void ofrecerDeshacer(String accion) {
        if (deshacerLista == null || getView() == null) return;
        Snackbar.make(getView(), accion, 8000)
                .setAction("Deshacer", v -> deshacer())
                .show();
    }

    private void deshacer() {
        if (deshacerLista == null || deshacerArea != currentRadioButtonId) {
            A1BASES.A47_Aviso.makeText(getActivity(), "Ya no se puede deshacer: el documento cambió",
                    Toast.LENGTH_SHORT).show();
            descartarDeshacer();
            return;
        }
        cancelarModoModificacionSiActivo();
        listaDocumento_ArrayLTT = deshacerLista;
        descartarDeshacer();
        procesarActualizacionCompleta();
        A1BASES.A47_Aviso.makeText(getActivity(), "Cambio deshecho", Toast.LENGTH_SHORT).show();
    }

    public void descartarDeshacer() {
        deshacerLista = null;
        deshacerArea = 0;
    }

    /** Cierra el modo modificación sin guardar (✕, escobita, limpiar, cambiar de documento o área). */
    public void cancelarModoModificacionSiActivo() {
        if (!enModoModificacion) return;
        valor_XEt.setText("");
        descripcion_XAtv.setText("");
        signo_XSp.setSelection(0);
        cuenta_XSp.setSelection(0);
        consecutivoItemRegistro_XTv.setText("0/0");
        consecutivoRegistroAModificar_StringStatic = "";
        finalizarModoModificacion();
        actualizarListView();
    }

    public void pedirPermisoAlDispositivo() {
        // PERMISOS PARA ANDROID 6 O SUPERIOR
        if (ContextCompat.checkSelfPermission(getActivity(), Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(getActivity(), new String[]
                            {Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    0);
        }
    }

    public void ocultarTeclado() {
        if (getActivity() == null || !isAdded()) return;
        A1BASES.A26_Teclado.ocultar(getActivity()); // ⭐ (14-nov) manejo único del teclado
    }

    private void calcularMovimientosOriginalesDelDocumento() {
        movimientosOriginalesDocumento_HashMap =
                calculator.calcularMovimientosOriginales(listaDocumento_ArrayLTT);
    }

    /**
     * Reconstruye el ajuste transitorio de saldos del documento en edición
     * (documentoCargadoParaEdicion + movimientosOriginalesDocumento_HashMap) para un documento
     * que llega restaurado desde la caché (botón verde / Canal D) y NO por
     * colocarDocConsultadoEnListaItemDoc(), único lugar que hasta ahora los establecía.
     *
     * Los movimientos originales se toman de la BD por número de documento, no de la lista
     * restaurada: esa lista puede ser un borrador ya editado, y contarlo como "original"
     * daría un Saldo 1 incorrecto.
     *
     * No toca la lista ni los TextViews; solo el estado que lee calcularSaldosTrasItems()
     * (saldo de cada renglón).
     */
    public void recalcularAjusteDeSaldosDesdeBD() {
        String doc = documentoABuscarParaEditar_XATv.getText().toString().trim();

        List<A3_2_TipoTransaccionesGetsYSets> originales = null;
        if (!doc.isEmpty()) {
            A23_QueryResult<A3_2_TipoTransaccionesGetsYSets> resultado =
                    a22QueryManager.queryTransactionsByDocument(doc);
            originales = (resultado != null) ? resultado.getDatos() : null;
        }

        if (originales == null || originales.isEmpty()) {
            // Sin documento en la BD no hay nada que restar: mismo criterio que la rama
            // "else" de colocarDocConsultadoEnListaItemDoc().
            documentoCargadoParaEdicion = false;
            movimientosOriginalesDocumento_HashMap.clear();
            return;
        }

        documentoCargadoParaEdicion = true;
        documentoEnEdicion_ID = doc;
        fisicoTocadoEnEdicion = false; // ⭐ (20-dic) ver B12.recalcularLineaConciliacion
        movimientosOriginalesDocumento_HashMap =
                calculator.calcularMovimientosOriginales(originales);
    }

    /**
     * ⭐ NUEVO (10-nov, Jorge): en Área 3 (updateDelete) el saldo de partida de cada cuenta
     * debe ser el saldo de la BD MENOS lo que ya aporta el documento en edición, para que Saldo 2
     * quede igual al saldo real. Ese ajuste dependía de que cada camino de entrada (consecutivo,
     * botón verde, F3_2_VerItemTransaccion) hubiera dejado listo documentoCargadoParaEdicion y
     * movimientosOriginalesDocumento_HashMap; al llegar desde F3_2 no siempre quedaba y Saldo 1
     * salía sin restar el documento (Bolsillo 83 − 45 = 38 en vez de 83). Ahora se recalcula
     * desde la BD justo antes de mostrar los saldos, igual para las tres formas de editar.
     */
    public void asegurarAjusteDeSaldosEnEdicion() {
        if (currentRadioButtonId == R.id.updateDelete_XRb) {
            recalcularAjusteDeSaldosDesdeBD();
        }
    }


    public void restaurarListenerRadioGroup() {
        optionsDoc_XRg.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId != -1 && checkedId != currentRadioButtonId) {
                procesarCambioDeRadioButton(checkedId);
            }
        });
    }

    public boolean hayDatosEnAreaActual() {
        // Verificación directa sin método auxiliar
        boolean hayRegistros = listaDocumento_ArrayLTT != null
                && listaDocumento_ArrayLTT.size() > 0;
        boolean hayValorEt   = valor_XEt != null
                && !valor_XEt.getText().toString().isEmpty();
        boolean hayDesc      = descripcion_XAtv != null
                && !descripcion_XAtv.getText().toString().isEmpty();
        boolean hayDoc       = documentoABuscarParaEditar_XATv != null
                && !documentoABuscarParaEditar_XATv.getText().toString().isEmpty();
        boolean hayPlantilla = descripcionABuscarEnPlantilla_XAtv != null
                && !descripcionABuscarEnPlantilla_XAtv.getText().toString().isEmpty();

        return hayRegistros || hayValorEt || hayDesc || hayDoc || hayPlantilla;
    }

    public void hacerBackupSilencioso(int radioButtonId) {
        int areaId = A5_CacheManager.radioButtonToAreaId(
                radioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        // ✅ Registros primero — emula CSV_RECORDS
        A5_CacheManager.guardarRegistros(getContext(), areaId, listaDocumento_ArrayLTT);
        
        // ✅ Encabezado después — emula CSV_HEADER
        A5_CacheManager.guardarEncabezado(getContext(), areaId, buildEncabezado());

        actualizarBadgeCache();
    }

    /**
     * Verifica si hay caché pendiente para el área indicada (antes revisaba File.exists()).
     * Se llama desde onResume() y procesarCambioDeRadioButton() — sin cambios en esos puntos.
     */
    public boolean existenBackupsPara(int radioButtonId) {

        int areaId = A5_CacheManager.radioButtonToAreaId(
                radioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        return A5_CacheManager.existeCache(getContext(), areaId);
    }

    public void restoreBackups(int radioButtonId) {
        int areaId = A5_CacheManager.radioButtonToAreaId(
                radioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        // 1. Limpiar antes de restaurar
        limpiarListaYAdaptador();

        // 2. Restaurar encabezado (18 campos de vistas)
        A5_CacheManager.Encabezado enc =
                A5_CacheManager.restaurarEncabezado(getContext(), areaId);
        if (enc != null) {
            aplicarEncabezadoAVistas(enc);
        }

        // 3. Restaurar registros
        // ⭐ CORRECCIÓN (14-nov, reportado por Jorge con capturas): los registros se leen en una
        // variable local y se asignan DESPUÉS de poner el número en "Editar Doc. #". Antes se
        // asignaban primero, y al cambiar el número (p. ej. 2834 → 2801 al intercambiar con
        // Espera o "Enviar a Área 3") el TextWatcher del campo (before > 0) vaciaba la lista
        // recién restaurada: Edición quedaba con el número pero "sin datos".
        ArrayList<A3_2_TipoTransaccionesGetsYSets> registrosRestaurados =
                A5_CacheManager.restaurarRegistros(getContext(), areaId);
        if (registrosRestaurados == null) {
            registrosRestaurados = new ArrayList<>(); // Inicialización de seguridad
        }

        // ⭐ NUEVO (1-oct, reportado por Jorge): el cuadro "Editar Doc. #" (documentoABuscarParaEditar_XATv)
        // también es el marcador real de "qué documento hay en este slot" que usa el botón verde
        // del Canal D (ver B13_NavigationManager.obtenerNumeroDocDeSlot) — no es solo cosmético,
        // así que no se puede vaciar siempre sin revisar primero. Ahora solo se restaura con el
        // número guardado en caché (campo_8_docBuscarEditar) cuando de verdad hay contenido
        // cargado (listaDocumento_ArrayLTT no vacía, recién calculado arriba); si no hay nada
        // cargado, se deja vacío en vez de mostrar un número suelto de una sesión vieja sin
        // documento real detrás.
        if (radioButtonId == R.id.updateDelete_XRb) {
            if (!registrosRestaurados.isEmpty() && enc != null
                    && enc.campo_8_docBuscarEditar != null
                    && !enc.campo_8_docBuscarEditar.isEmpty()) {
                documentoABuscarParaEditar_XATv.setText(enc.campo_8_docBuscarEditar);
                documentoABuscarParaEditar_XATv.setBackgroundColor(Color.parseColor("#90E0D8"));
            } else {
                documentoABuscarParaEditar_XATv.setText("");
                documentoABuscarParaEditar_XATv.setBackgroundColor(Color.parseColor("#FDFDF9"));
            }
            // La lista de documentos del desplegable (adapterConsecutivoDocAz) también quedaba
            // desactualizada hasta que la pantalla se recreaba por completo — se refresca aquí
            // contra la BD cada vez que se entra/restaura esta área.
            dynamicQueryByDocumentinUpdate();
        }
        // ⭐ (14-nov) ahora sí: la lista restaurada, ya con el número puesto.
        listaDocumento_ArrayLTT = registrosRestaurados;

        // ⭐ NUEVO (29-oct, reportado por Jorge con captura de pantalla): "Físico"
        // (inputPhysicalVsAccounting_XEt) se restauraba desde la caché en aplicarEncabezadoAVistas(),
        // pero la cuenta de "A conciliar" (cuentaConciliacion_XSp) nunca se restauraba junto con
        // él — sin cuenta seleccionada, digitarFisicoVsSaldoConciliacion() se niega a calcular
        // (ver su guard) y lo que queda en pantalla (Saldo/Dif.) es simplemente lo que había
        // ANTES de salir del área, sin relación con el Físico recién restaurado — de ahí el
        // "Dif. -5" que no corresponde a nada. Ahora se restaura también la cuenta (ya se
        // guardaba en caché, campo_11_cuentaConcilia, pero no se usaba) y se fuerza el recálculo
        // de una vez, sin esperar al callback diferido del Spinner — mismo patrón ya usado en
        // entrarModoModificacionDesdeItem() (setSelection + llamada explícita).
        if (enc != null && enc.campo_11_cuentaConcilia != null
                && !enc.campo_11_cuentaConcilia.isEmpty()
                && cuentasConciliablesAZ_List != null) {
            int posicionCuentaConciliar =
                    cuentasConciliablesAZ_List.indexOf(enc.campo_11_cuentaConcilia);
            if (posicionCuentaConciliar >= 0) {
                // ⭐ NUEVO (29-oct): escudo para que el nuevo "limpiar Físico al cambiar de
                // cuenta" (RecordDocumentUnit.setupConciliacionSpinner, pedido de Jorge) no
                // borre el Físico que se acaba de restaurar aquí — el aviso de selección del
                // Spinner llega diferido (post), así que el escudo se apaga un momento después,
                // no de inmediato (mismo criterio que estaRestaurando más abajo).
                restaurandoConciliacion = true;
                cuentaConciliacion_XSp.setSelection(posicionCuentaConciliar);
                cuentaConciliacion_XSp.postDelayed(() -> restaurandoConciliacion = false, 100);
            }
        }
        digitarFisicoVsSaldoConciliacion();

        actualizarListView();

        // ⭐ AQUÍ APAGAMOS EL ESCUDO
        // Usamos un pequeño post para asegurar que el Spinner procese el cambio
        // antes de reactivar la lógica pesada.
        cuentaConciliacion_XSp.postDelayed(() -> estaRestaurando = false, 100);

        // 4. Actualizar contador
        int total = listaDocumento_ArrayLTT != null
                ? listaDocumento_ArrayLTT.size() : 0;
        consecutivoItemRegistro_XTv.setText(
                total > 0 ? "Item:\n" + total + "/" + total : "0/0");

        sumarItemListaDocumento();
        actualizarSumasListado();
        inputPhysicalVsAccounting_XEt.requestFocus();
    }

    public void eliminarBackups(int radioButtonId) {
        int areaId = A5_CacheManager.radioButtonToAreaId(
                radioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        A5_CacheManager.eliminar(getContext(), areaId);
        actualizarBadgeCache();
    }

    //
    // 1
    public void setVisibilityGoneTodo() {
        uiState.setVisibilityGoneTodo();
    }

    // 2
    public void mostrarAreaCorrespondiente(int radioButtonId) {
        uiState.mostrarAreaCorrespondiente(radioButtonId);
        // ⭐ (11-nov) el botón "En espera" está en la fila común de botones: se muestra u oculta
        // según el área que queda visible (solo en Edición).
        if (navManager != null) navManager.actualizarVisibilidadBotonVerde();
        // ⭐ (11-nov, Jorge): "Fecha" de la plantilla vive ahora en la fila común de botones;
        // fuera de Plantilla se oculta del todo. Dentro de Plantilla, B14 la sigue mostrando u
        // ocultando (VISIBLE / INVISIBLE) como antes; aquí solo se le devuelve su lugar.
        boolean enPlantilla = radioButtonId == R.id.template_XRb;
        if (assignedDateInTemplate_XChB != null) {
            if (!enPlantilla) {
                assignedDateInTemplate_XChB.setVisibility(View.GONE);
            } else if (assignedDateInTemplate_XChB.getVisibility() == View.GONE) {
                assignedDateInTemplate_XChB.setVisibility(View.INVISIBLE);
            }
        }
        if (dateInTemplate_XTv != null) {
            dateInTemplate_XTv.setVisibility(enPlantilla ? View.VISIBLE : View.GONE);
        }
        // ⭐ CAMBIO (16-nov, Jorge): el alto de la lista de registros se calcula según la pantalla,
        // para que llegue hasta abajo dejando un margen en cualquier equipo (con alto fijo, en el
        // 13T se salía del margen y en la Pad 5 sobraba espacio). Antes: 265/280/315 dp fijos.
        ajustarAltoListaRegistros();
    }

    /** Alto de la lista = desde su borde superior hasta el fondo visible, menos 16 dp de margen. */
    public void ajustarAltoListaRegistros() {
        if (listaDocumento_XLv == null) return;
        listaDocumento_XLv.post(() -> {
            if (!isAdded() || getActivity() == null) return;
            android.graphics.Rect visible = new android.graphics.Rect();
            getActivity().getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);
            int[] pos = new int[2];
            listaDocumento_XLv.getLocationInWindow(pos);
            float d = getResources().getDisplayMetrics().density;
            int alto = visible.bottom - pos[1] - Math.round(16 * d);
            int minimo = Math.round(150 * d);
            if (alto < minimo) alto = minimo;
            ViewGroup.LayoutParams lp = listaDocumento_XLv.getLayoutParams();
            if (lp != null && lp.height != alto) {
                lp.height = alto;
                listaDocumento_XLv.setLayoutParams(lp);
            }
        });
    }

    // 3
    public void setvisibleCreateDespuesDeEditar() {
        uiState.setvisibleCreateDespuesDeEditar();
    }

    // 4
    public void setvisibleTemplateDespuesDeEditar() {
        uiState.setvisibleTemplateDespuesDeEditar();
    }

    // 5
    public void setvisibleUpdateAndDeleteDespuesDeRecibirBundle() {
        uiState.setvisibleUpdateAndDeleteDespuesDeRecibirBundle();
    }

    // 6
    public void setInvisibleTemplateAntesDeEditar() {
        uiState.setInvisibleTemplateAntesDeEditar();
    }

    // 7
    public void setInvisibleUpdateAndDeleteAntesDeEditar() {
        uiState.setInvisibleUpdateAndDeleteAntesDeEditar();
    }

    // 9
    public void setVisibilityVisibleAreasForUpdateAndDelete() {
        uiState.setVisibilityVisibleAreasForUpdateAndDelete();
    }

    public void ejecutarLimpiezaDeInterfaz() {
        clearViewsValuesForInitializeCRUD();

        if (listaDocumento_ArrayLTT != null) {
            listaDocumento_ArrayLTT.clear();
        }
        if (conexionListDocumentForGeneralWithListView_Adaptador1_TipoT != null) {
            conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        }
        if (consecutivoItemRegistro_XTv != null) {
            consecutivoItemRegistro_XTv.setText("0/0");
        }
    }

    public void configurarValidadorProrrateable() {
        descripcion_XAtv.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                String texto = s.toString();

                // Solo validar si contiene indicios de formato prorrateable
                if (!texto.contains("[") && !texto.contains("(")) {
                    ocultarTooltipValidacion();
                    return;
                }

                A10_3_ValidadorProrrateable.ResultadoValidacion resultado =
                        A10_3_ValidadorProrrateable.validarFormato(texto);

                if (!resultado.esValido) {
                    // ❌ Error en formato
                    mostrarTooltipValidacion(
                            "❌",
                            resultado.mensaje + "\n💡 " + resultado.sugerencia,
                            Color.parseColor("#D32F2F"), // Texto rojo
                            Color.parseColor("#FFEBEE")  // Fondo rojo claro
                    );
                } else if (!resultado.mensaje.isEmpty()) {
                    // ✅ Formato correcto
                    mostrarTooltipValidacion(
                            "✅",
                            resultado.mensaje,
                            Color.parseColor("#388E3C"), // Texto verde
                            Color.parseColor("#E8F5E9")  // Fondo verde claro
                    );
                } else {
                    ocultarTooltipValidacion();
                }
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
        });

        // Ocultar popup cuando el campo pierde foco
        descripcion_XAtv.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                ocultarTooltipValidacion();
            }
        });
    }

    public void procesarSalidaApp() {
        // Hacer backup silencioso si hay datos
        if (hayDatosEnAreaActual()) {
            hacerBackupSilencioso(currentRadioButtonId);
        }

        // Ocultar todas las áreas
        setVisibilityGoneTodo();

        // Mostrar Snackbar de confirmación
        View rootView = getView();
        if (rootView != null) {
            showSnackbar(
                    rootView,
                    "¿Desea salir de la aplicación?",
                    5000,
                    Color.parseColor("#E91E63"),
                    Color.WHITE,
                    R.id.guardarCambiosALaBD,
                    "Aceptar",
                    Color.YELLOW,
                    view -> {
                        if (getActivity() != null) {
                            getActivity().finishAffinity();
                        }
                        A1BASES.A47_Aviso.makeText(getActivity(), "Aplicación cerrada", Toast.LENGTH_SHORT).show();
                    }
            );
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        A1BASES.A41_Conciliacion.ocultarBotonVolver(getActivity()); // ⭐ (29-nov) solo se ve sobre F1
        A1BASES.A52_VolverInformes.ocultar(getActivity()); // ⭐ (1-ene-2027) ◀ Volver a Informes
        A1BASES.A42_Vencimientos.ocultarIndicador(getActivity()); // ⭐ (30-nov) vencimientos
        A1BASES.A46_IndicadorConciliacion.ocultar(getActivity()); // ⭐ (8-dic) ⚖

        // Instancia recién creada por la navegación desde F3_2 que aún no procesó el documento
        // recibido: su pantalla está en blanco solo porque todavía no se cargó. Si continuara,
        // el else de más abajo borraría los registros del slot 3 (el documento que estaba en
        // Edición) justo antes de que se pase a Espera.
        if (bundleF3_2Pendiente) {
            return;
        }

        if (saliendoHaciaF2) return;
        if (getContext() == null || currentRadioButtonId == 0) return;

        // ✅ GUARDIA — backup bueno ya existe, no sobreescribir
        if (estaRestaurandoCanalA) {
            Log.d("hacer_backup", "onPause — SKIP backup, restaurando canal A");
            return;
        }

        nombreIdrB = getResources().getResourceEntryName(currentRadioButtonId);
        int areaIdActual = A5_CacheManager.radioButtonToAreaId(
                currentRadioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);

        getContext().getSharedPreferences("MyAppPreferences", Context.MODE_PRIVATE)
                .edit()
                .putInt("lastSelectedRadioButtonId", currentRadioButtonId)
                .apply();

        if (hayDatosEnAreaActual()) {
            hacerBackupSilencioso(currentRadioButtonId);
            vieneDeHome = true;
        } else {
            A5_CacheManager.eliminarRegistrosCache(getContext(), areaIdActual);
            vieneDeHome = false;
        }
    }

    @Override
    public void onStop() {
        super.onStop();

        // ════════════════════════════════════════════════════════════════
        // NINGÚN CANAL tiene lógica aquí.
        // Solo cierre de DB como recurso del sistema.
        // ════════════════════════════════════════════════════════════════
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    // Router — evaluates flags in strict priority order, delegates to each canal.
    // Zero business logic here — routing only.
    // Priority: 1=CanalA (NavController)  2=CanalB (Home/system)
    //           3=CanalD (return from F2)  4=CanalInicio (first load)
    // Canal C never passes through onStart — it lives in onChange().

    @Override
    public void onStart() {
        super.onStart();
        if (getActivity() == null || !isAdded() || getView() == null) return;
        if (getContext() == null) return;

        // ✅ Recuperar bandera que sobrevive muerte de proceso
        if (savedInstanceState != null
                && savedInstanceState.getBoolean("vieneDeNavController", false)) {
            vieneDeNavController = true;
            currentRadioButtonId = savedInstanceState.getInt("radioButtonIdCanalA", 0);
        }

        if (vieneDeNavController) { ejecutarCanalA(); return; }
        if (vieneDeHome)          { ejecutarCanalB(); return; }
        if (vieneDeVerItemTransaccion) { ejecutarCanalD(); return; }

        ejecutarCanalInicio();
    }

    private void ejecutarCanalInicio() {
        navManager.ejecutarCanalInicio();
    }


    @Override
    public void onDestroyView() {
        super.onDestroyView();
        vieneDeNavController = true;

        if (getContext() != null && currentRadioButtonId != 0) {
            getContext().getSharedPreferences("MyAppPreferences", Context.MODE_PRIVATE)
                    .edit()
                    .putInt("lastSelectedRadioButtonId", currentRadioButtonId)
                    .putInt("areaGuardadaCanalA", currentRadioButtonId)
                    .apply();
        }

        // ✅ onPause() ya hizo el backup — aquí solo SharedPreferences
        // No es necesario guardar de nuevo, el proceso puede haber cambiado
        Log.d("CanalA", "onDestroyView — backup ya fue hecho en onPause()");

        ocultarTooltipValidacion();
        if (popupValidacion != null) popupValidacion = null;
    }

    @Override
    public void onResume() {
        super.onResume();
        // Intentionally empty (aparte del badge) — restoration logic runs in onStart()
        actualizarBadgeAuditoria();
        actualizarBadgeCache();
        reabrirConsultaSiQuedoAbierta();
        A1BASES.A41_Conciliacion.actualizarBotonVolver(getActivity()); // ⭐ (29-nov) ⚖ Volver a conciliar
        A1BASES.A52_VolverInformes.actualizarBoton(getActivity()); // ⭐ (1-ene-2027) ◀ Volver a Informes
        A1BASES.A42_Vencimientos.actualizarIndicador(getActivity()); // ⭐ (30-nov) ⏰ vencimientos
        A1BASES.A48_CatalogoArticulos.ofrecerSiPendiente(getActivity()); // ⭐ (10-dic, BD v44) una sola vez
        A1BASES.A46_IndicadorConciliacion.actualizar(getActivity()); // ⭐ (8-dic) ⚖ conciliación
        prepararBotonMetaCompras(); // ⭐ (20-dic) 🛒
        // ⭐ (15-dic) Documento pedido desde la conciliación (📝 A existente) estando en F2.
        if (pendienteAbrirEnEdicion != null && getView() != null) {
            final String doc = pendienteAbrirEnEdicion;
            pendienteAbrirEnEdicion = null;
            getView().postDelayed(() -> {
                if (isAdded()) abrirDocumentoEnEdicionYLuego(doc, () -> { });
            }, 400);
        }
    }

    /** ⭐ (20-dic, Jorge) 🛒 acumulado de compras del mes (cuentas con meta, A50). */
    private void prepararBotonMetaCompras() {
        View v = getView();
        if (v == null) return;
        View bt = v.findViewById(R.id.metaCompras_XBt);
        if (bt == null) return;
        bt.setVisibility(A1BASES.A50_MetaCompras.hayMetas(getActivity()) ? View.VISIBLE : View.GONE);
        bt.setOnClickListener(x -> {
            String doc = "";
            if (listaDocumento_ArrayLTT != null && !listaDocumento_ArrayLTT.isEmpty()) {
                doc = listaDocumento_ArrayLTT.get(0).tipoTget_1DocumentoMetodoEnA5();
            } else if (nuevoNumeroDocEnAdicionar_String != null) {
                doc = nuevoNumeroDocEnAdicionar_String;
            }
            int fecha = DateOfDocument_Integer != null ? DateOfDocument_Integer : 0;
            if (listaDocumento_ArrayLTT != null && !listaDocumento_ArrayLTT.isEmpty()) {
                Integer fd = listaDocumento_ArrayLTT.get(0).tipoTget_8FechaInicialMetodoEnA5();
                if (fd != null && fd >= 19000101) fecha = fd;
            }
            A1BASES.A50_MetaCompras.mostrarResumen(getActivity(), doc, fecha, listaDocumento_ArrayLTT);
        });
    }

    /** ⭐ (27-dic, Jorge) 📒 Auxiliar desde la conciliación: consulta de la cuenta, como si se escribiera. */
    public void abrirConsultaDeCuenta(String cuenta) {
        if (buscarCuentaParaTransaccionest_XAT == null || TextUtils.isEmpty(cuenta)) return;
        buscarCuentaParaTransaccionest_XAT.setText(cuenta);
        buscarCuentaParaTransaccionest_XAT.dismissDropDown();
        verTransaccionesPorCuentaConAutocompeteText();
    }

    /** ⭐ (15-dic) Documento a abrir en Edición al llegar a F1 (lo deja A41). */
    public static String pendienteAbrirEnEdicion = null;

    // ⭐ NUEVO (11-nov, Jorge): si el usuario tenía abierta la consulta de una cuenta (F3_2) y se
    // fue a otro fragment del menú, al volver a F1 se reabre. Con el botón de inicio la consulta
    // no se destruye (instanciaViva) y no hace falta. Si la app se cierra, esta marca (static) se
    // pierde y la consulta no se reabre, que es lo natural.
    public static String consultaAbiertaEnSesion = null;

    private void reabrirConsultaSiQuedoAbierta() {
        final String cuenta = consultaAbiertaEnSesion;
        if (TextUtils.isEmpty(cuenta)) return;
        Bundle args = getArguments();
        if (args != null && args.containsKey("keyDocumentNumber")) return; // viene a editar un doc.
        View v = getView();
        if (v == null) return;
        v.postDelayed(() -> {
            // ⭐ CAMBIO (11-nov, Logcat de Jorge: "visible=true" al volver y sin verse): la
            // consulta NO se pierde al irse por el menú. F3_2 se agrega al mismo contenedor que el
            // NavHost; al volver, la vista nueva de F1 se dibuja ENCIMA de la consulta, que sigue
            // viva debajo. Basta con traerla al frente. Solo si no existe se abre de nuevo.
            if (!isAdded() || buscarCuentaParaTransaccionest_XAT == null) return;
            if (traerConsultaAlFrente()) return;
            buscarCuentaParaTransaccionest_XAT.setText(cuenta);
            buscarCuentaParaTransaccionest_XAT.dismissDropDown();
            verTransaccionesPorCuentaConAutocompeteText();
        }, 300);
    }

    // ═══════════════════════════════════════════════════════════════
    // CANAL A — Regreso desde el menú lateral
    // Comportamiento: recreación total del Fragment.
    // El backup ya se hizo en onDestroyView() al salir.
    // Aquí solo se restaura el área correcta y se ofrece el diálogo.
    // ═══════════════════════════════════════════════════════════════

    private void ejecutarCanalA() {
        navManager.ejecutarCanalA();
    }

    private void ejecutarCanalB() {
        navManager.ejecutarCanalB();
    }

    private void ejecutarCanalD() {
        navManager.ejecutarCanalD();
    }

    private void procesarCambioDeRadioButton(int nuevoRadioButtonId) {
        navManager.procesarCambioDeRadioButton(nuevoRadioButtonId);
    }

    public void mostrarDialogoRestauracionUnificado(int radioButtonIdDestino, boolean esDesdeOnResume) {
        navManager.mostrarDialogoRestauracionUnificado(radioButtonIdDestino, esDesdeOnResume);
    }

    /** Escenario C — "✏️ Editar esta área" desde A9_VisorTablasDialogo. */
    public void irAAreaYRestaurarDesdeVisor(int areaId) {
        navManager.irAAreaYRestaurarDesdeVisor(areaId);
    }

    /** Escenario C — "🔄 Enviar a Área 3" desde la pestaña "Espera" del panel de auditoría. */
    public void irAEsperaYIntercambiarDesdeVisor() {
        antesDeTraerDeEspera(true); // ⭐ (14-nov) pregunta si Edición tiene un documento
    }

    /**
     * ⭐ NUEVO (14-nov, Jorge): antes de traer el documento de Espera a Edición (botón verde ⇄ o
     * "Enviar a Área 3"), si Edición tiene un documento se pregunta:
     *   "Intercambiar ⇄" (el de Edición pasa a Espera) / "Cerrar X y traer Y" (Espera queda
     *   vacía) / "Cancelar". Si Edición está vacía, se trae directo.
     */
    public void antesDeTraerDeEspera(boolean desdeVisor) {
        String enEspera = navManager.obtenerNumeroDocDeSlot(A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
        String enEdicion = "";
        boolean conCambios = false;
        if (currentRadioButtonId == R.id.updateDelete_XRb) {
            if (listaDocumento_ArrayLTT != null && !listaDocumento_ArrayLTT.isEmpty()) {
                enEdicion = documentoABuscarParaEditar_XATv.getText().toString().trim();
                conCambios = !enEdicion.isEmpty()
                        && (!documentoCargadoParaEdicion || hayCambiosSinGuardar(enEdicion));
            }
        } else {
            ArrayList<A3_2_TipoTransaccionesGetsYSets> regs = A5_CacheManager.restaurarRegistros(
                    getContext(), A1_1_AyudanteBD.AREA_UPDATE);
            if (regs != null && !regs.isEmpty()) {
                String n = navManager.obtenerNumeroDocDeSlot(A1_1_AyudanteBD.AREA_UPDATE);
                enEdicion = "?".equals(n) ? "" : n;
            }
        }
        Runnable intercambio = desdeVisor ? navManager::irAEsperaYIntercambiarDesdeVisor
                : navManager::intercambiarSlot3YSlot4CanalD;
        if (enEdicion.isEmpty()) {
            intercambio.run(); // Edición vacía: el de Espera pasa a Edición y Espera queda vacía
            return;
        }
        String texto = "En Edición tienes el documento " + enEdicion
                + (conCambios ? ", con cambios sin guardar" : "") + ". Al traer el " + enEspera
                + " de Espera, ¿qué hago con el " + enEdicion + "?";
        new androidx.appcompat.app.AlertDialog.Builder(getActivity())
                .setTitle("Traer de Espera")
                .setView(A1BASES.A20_Informacion.vista(getActivity(), texto))
                .setCancelable(false)
                .setPositiveButton("Intercambiar ⇄", (d, w) -> intercambio.run())
                .setNeutralButton((conCambios ? "Descartar " : "Cerrar ") + enEdicion,
                        (d, w) -> navManager.traerDeEsperaCerrandoEdicion(desdeVisor))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /**
     * Escenario C — "🗑️ Borrar backup" desde A9_VisorTablasDialogo. Si el
     * área que se acaba de borrar en el panel es la que está visible ahora
     * mismo en esta pantalla, también se limpia visualmente (si no, el
     * usuario seguía viendo en pantalla datos que ya no existen en caché).
     */
    public void limpiarAreaVisibleSiCoincide(int areaId) {
        int areaVisible = A5_CacheManager.radioButtonToAreaId(
                currentRadioButtonId,
                R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);
        if (areaVisible == areaId) {
            ejecutarLimpiezaDeInterfaz();
        }
    }
    private void cargarDocumentoEnArea3CanalD(String documentoRecibido) {
        navManager.cargarDocumentoEnArea3CanalD(documentoRecibido);
        abrirItemPendienteDeAuditoriaSiExiste();
    }

    public void intercambiarSlot3YSlot4CanalD() {
        navManager.intercambiarSlot3YSlot4CanalD();
    }

    public void actualizarVisibilidadBotonVerde() {
        navManager.actualizarVisibilidadBotonVerde();
    }

    private void mostrarMensajeLightCanalD(String mensaje) {
        navManager.mostrarMensajeLightCanalD(mensaje);
    }

    //limpiarListaYAdaptador() — método nuevo auxiliar que centraliza la limpieza:
    public void limpiarListaYAdaptador() {
        cancelarModoModificacionSiActivo(); // ⭐ (14-nov) cargar/restaurar otro documento cierra el modo
        descartarDeshacer();
        if (listaDocumento_ArrayLTT != null) {
            listaDocumento_ArrayLTT.clear();
        }
        if (conexionListDocumentForGeneralWithListView_Adaptador1_TipoT != null) {
            conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
        }
        if (consecutivoItemRegistro_XTv != null) {
            consecutivoItemRegistro_XTv.setText("0/0");
        }
    }

    //verTransaccionesPorCuentaConAutocompeteText() — hacer backup explícito ANTES de navegar, no depender de onPause():
    public void verTransaccionesPorCuentaConAutocompeteText() {
        try {
            // ⭐ CANAL D — Backup silencioso de salida hacia F2.
            // Respeta identidad referencial: cada área guarda en su slot propio.
            // create_XRb→slot1, template_XRb→slot2, updateDelete_XRb→slot3.
            // El slot 3 NO se toca si el usuario viene de área 1 o 2.
            saliendoHaciaF2 = true;

            int areaIdSalida = A5_CacheManager.radioButtonToAreaId(
                    currentRadioButtonId,
                    R.id.create_XRb, R.id.template_XRb, R.id.updateDelete_XRb);
            if (hayDatosEnAreaActual()) {
                hacerBackupSilenciosoCanalD(areaIdSalida);
                //hacerBackupSilencioso(currentRadioButtonId);//aqui 1
                Log.d("foco", "aqui 2");

            }

            // Persistir área origen para referencia
            getActivity().getSharedPreferences("MyAppPreferences", Context.MODE_PRIVATE)
                    .edit()
                    .putInt("areaOrigenCanalD", areaIdSalida)
                    .apply();

            String accountToQuery = buscarCuentaParaTransaccionest_XAT
                    .getText().toString();
            consultaAbiertaEnSesion = accountToQuery; // ⭐ (11-nov) para reabrirla al volver

            Fragment fragment = new F3_2_VerItemTransaccion();
            Bundle bundle = new Bundle();
            bundle.putString("keyAccount", accountToQuery);
            fragment.setArguments(bundle);

            getActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.contenedor_fragments_f0_Xf, fragment)
                    .addToBackStack("F3_2_VerItemTransaccion")
                    .commit();

            saliendoHaciaF2 = false;

        } catch (Exception e) {
            saliendoHaciaF2 = false;
            A1BASES.A47_Aviso.makeText(getActivity(),
                    "No se puede ver la vista", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Este método está GARANTIZADO antes de matar el proceso
        if (getContext() == null || currentRadioButtonId == 0) return;
        if (!hayDatosEnAreaActual()) return;

        // Backup inmediato — SQLite persiste aunque el proceso muera.
        // Un fragmento sin vista (instancia anterior de F1 que quedó en la pila de navegación
        // al volver de F3_2) NO respalda: sus campos y su lista son de antes y pisarían el
        // slot 3 con un documento viejo.
        if (getView() != null) {
            hacerBackupSilencioso(currentRadioButtonId);
        }

        // Guardar bandera para que onStart() sepa que debe restaurar
        outState.putInt("radioButtonIdCanalA", currentRadioButtonId);
        outState.putBoolean("vieneDeNavController", true);

        Log.d("CanalA", "onSaveInstanceState — backup garantizado area="
                + currentRadioButtonId);
    }

    // Builds a cache header snapshot from all current view values.
    // Called by both hacerBackupSilencioso and hacerBackupSilenciosoCanalD.
    private A5_CacheManager.Encabezado buildEncabezado() {
        A5_CacheManager.Encabezado enc = new A5_CacheManager.Encabezado();

        enc.campo_0_otraFechaChb     = String.valueOf(assignedOtherDateInCreateNew_XChB.isChecked());
        enc.campo_1_otraFechaTv      = otherDateInCreateNew_XTv.getText().toString();
        enc.campo_2_descPlantilla    = descripcionABuscarEnPlantilla_XAtv.getText().toString();
        enc.campo_3_fechaUpdate      = dateInUpdate_XTv.getText().toString();
        enc.campo_4_fechaChbTemplate = String.valueOf(assignedDateInTemplate_XChB.isChecked());
        enc.campo_5_numDocPlantilla  = consecutivoNuevoDocEnPLantilla_XTv.getText().toString();
        enc.campo_6_fechaTemplate    = dateInTemplate_XTv.getText().toString();
        enc.campo_7_docFechaBase     = documentoYFechaInicialBaseDeLaPLantilla_XTv.getText().toString();
        enc.campo_8_docBuscarEditar  = documentoABuscarParaEditar_XATv.getText().toString();
        enc.campo_9_otraFechaUpChb   = String.valueOf(assignedOtherDateInUpdate_XChB.isChecked());
        enc.campo_10_cambioFechaUp   = changeOfDateInUpdate_XTv.getText().toString();

        enc.campo_11_cuentaConcilia  = (cuentaConciliacion_XSp.getAdapter() != null
                && cuentaConciliacion_XSp.getAdapter().getCount() > 0)
                ? cuentaConciliacion_XSp.getSelectedItem().toString() : "";

        enc.campo_12_fisico          = inputPhysicalVsAccounting_XEt.getText().toString();
        enc.campo_13_valor           = valor_XEt.getText().toString();
        enc.campo_14_descripcion     = descripcion_XAtv.getText().toString();

        enc.campo_15_signo           = (signo_XSp.getAdapter() != null
                && signo_XSp.getAdapter().getCount() > 0)
                ? signo_XSp.getSelectedItem().toString() : "";

        enc.campo_16_cuentaAtv       = cuenta_XAtv.getText().toString();
        enc.campo_17_cuentaSp        = (cuenta_XSp.getAdapter() != null
                && cuenta_XSp.getAdapter().getCount() > 0)
                ? cuenta_XSp.getSelectedItem().toString() : "";

        return enc;
    }

    // ═══════════════════════════════════════════════════════════════
    // ⭐ REDISEÑO (14-nov, Jorge): un solo flujo para elegir el documento de Edición.
    // El número de F1 ya no se escribe: se elige en la ventana 📅 (autocomplete del número o
    // lista por fecha) o con el ↻. Antes de cambiar de documento, con la lista del abierto
    // todavía intacta, se pregunta siempre (14-nov), indicando si tiene cambios sin guardar:
    // "Pasar a Espera ⇄" (si está libre) / "Descartar y abrir" / "Cancelar".
    // (Reemplaza la copia de rescate en memoria del 13-nov, que dependía de la escritura.)
    // ═══════════════════════════════════════════════════════════════

    /** Abre un documento en Edición desde la ventana 📅 (en cualquier área). */
    public void abrirDocumentoEnEdicion(String documento) {
        if (documento == null || documento.trim().isEmpty()) return;
        final String doc = documento.trim();
        if (currentRadioButtonId != R.id.updateDelete_XRb) {
            optionsDoc_XRg.check(R.id.updateDelete_XRb); // mismo camino que tocar el área Edición
        }
        String abierto = documentoABuscarParaEditar_XATv.getText().toString().trim();
        if (doc.equals(abierto) && documentoCargadoParaEdicion) return; // ya está abierto
        antesDeCambiarDocumento(doc, () -> {
            documentoABuscarParaEditar_XATv.setText(doc);
            documentoABuscarParaEditar_XATv.dismissDropDown();
            if (documentoABuscarParaEditar_XATv.getOnItemClickListener() != null) {
                documentoABuscarParaEditar_XATv.getOnItemClickListener().onItemClick(null, null, 0, 0);
            }
        });
    }

    /**
     * ⭐ (10-dic, Jorge, pendiente 11) Abre el documento en Edición (con el mismo control de
     * Espera ⇄ / cerrar / cancelar) y, ya cargado, ejecuta "despues" (p. ej. agregar las líneas
     * de un vencimiento). Si el usuario cancela, "despues" no se ejecuta.
     */
    public void abrirDocumentoEnEdicionYLuego(String documento, Runnable despues) {
        if (documento == null || documento.trim().isEmpty()) return;
        final String doc = documento.trim();
        if (currentRadioButtonId != R.id.updateDelete_XRb) {
            optionsDoc_XRg.check(R.id.updateDelete_XRb);
        }
        String abierto = documentoABuscarParaEditar_XATv.getText().toString().trim();
        if (doc.equals(abierto) && documentoCargadoParaEdicion) { // ya está abierto
            listaDocumento_XLv.post(despues);
            return;
        }
        antesDeCambiarDocumento(doc, () -> {
            documentoABuscarParaEditar_XATv.setText(doc);
            documentoABuscarParaEditar_XATv.dismissDropDown();
            if (documentoABuscarParaEditar_XATv.getOnItemClickListener() != null) {
                documentoABuscarParaEditar_XATv.getOnItemClickListener().onItemClick(null, null, 0, 0);
            }
            listaDocumento_XLv.post(despues); // tras el cambio de área y la carga
        });
    }

    /** ⭐ (10-dic, pendiente 11) true si Edición tiene cargado ese documento. */
    public boolean enEdicionDocumento(String documento) {
        return currentRadioButtonId == R.id.updateDelete_XRb && documentoCargadoParaEdicion
                && documento != null && documento.trim().equals(documentoABuscarParaEditar_XATv.getText().toString().trim());
    }

    /** ⭐ (10-dic, pendiente 11) Número del documento abierto en Edición ("" si no hay). */
    public String documentoAbiertoEnEdicion() {
        if (currentRadioButtonId != R.id.updateDelete_XRb || !documentoCargadoParaEdicion
                || listaDocumento_ArrayLTT == null || listaDocumento_ArrayLTT.isEmpty()) return "";
        return documentoABuscarParaEditar_XATv.getText().toString().trim();
    }

    /** ⭐ (10-dic, pendiente 11) Agrega líneas al final del documento en pantalla y refresca todo. */
    public void agregarLineasExternas(java.util.List<A3_2_TipoTransaccionesGetsYSets> lineas) {
        if (lineas == null || lineas.isEmpty()) return;
        listaDocumento_ArrayLTT.addAll(lineas);
        procesarActualizacionCompleta(); // A conciliar, sumas y lista
        listaDocumento_XLv.post(() -> listaDocumento_XLv.setSelection(listaDocumento_ArrayLTT.size() - 1));
    }

    /** ¿Alguna línea del documento en pantalla tiene esta descripción? */
    public boolean tieneLineaConDescripcion(String descripcion) {
        if (descripcion == null || listaDocumento_ArrayLTT == null) return false;
        for (A3_2_TipoTransaccionesGetsYSets t : listaDocumento_ArrayLTT) {
            if (descripcion.equals(t.tipoTget_6DescripcionMetodoEnA5())) return true;
        }
        return false;
    }

    /**
     * Control del documento abierto en Edición, antes de cambiarlo.
     * ⭐ (14-nov, Jorge): pregunta SIEMPRE que haya un documento abierto, tenga o no cambios —
     * el usuario puede necesitarlo aunque no lo haya modificado. Opciones: "Pasar a Espera ⇄"
     * (si Espera está libre), "Cerrar y abrir" / "Descartar y abrir" (según haya cambios) y
     * "Cancelar".
     */
    public void antesDeCambiarDocumento(String nuevoDocumento, Runnable cambiar) {
        String abierto = documentoABuscarParaEditar_XATv.getText().toString().trim();
        if (abierto.isEmpty() || listaDocumento_ArrayLTT == null || listaDocumento_ArrayLTT.isEmpty()) {
            cambiar.run(); // Edición vacía: no hay nada que proteger
            return;
        }
        boolean conCambios = !documentoCargadoParaEdicion || hayCambiosSinGuardar(abierto);
        // ⭐ (14-nov, Jorge): con Espera ocupada también se ofrece pasar el abierto a Espera,
        // reemplazando el que está allí (mismo criterio que ya usa el Canal D desde F3_2). Si el
        // de Espera tiene cambios sin guardar, se advierte que se pierden.
        ArrayList<A3_2_TipoTransaccionesGetsYSets> registrosEspera = A5_CacheManager.restaurarRegistros(
                getContext(), A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
        boolean esperaOcupada = registrosEspera != null && !registrosEspera.isEmpty();
        String enEspera = esperaOcupada ? navManager.obtenerNumeroDocDeSlot(A1_1_AyudanteBD.AREA_UPDATE_ESPERA) : "";
        boolean esperaConCambios = esperaOcupada && hayCambiosSinGuardar(enEspera, registrosEspera);
        String destino = nuevoDocumento == null || nuevoDocumento.isEmpty()
                ? "cambiar de documento" : "abrir el " + nuevoDocumento;
        String texto = "Tienes abierto el documento " + abierto
                + (conCambios ? ", con cambios sin guardar" : " (sin cambios)")
                + ". ¿Qué hago con él antes de " + destino + "?"
                + (esperaOcupada ? "\n\nEspera tiene el " + enEspera + "; si pasas el " + abierto
                + " a Espera, el " + enEspera + " sale de Espera"
                + (esperaConCambios ? " y SE PIERDEN sus cambios sin guardar." : " (no tiene cambios).")
                : "");
        androidx.appcompat.app.AlertDialog.Builder b = new androidx.appcompat.app.AlertDialog.Builder(getActivity())
                .setTitle(conCambios ? "Cambios sin guardar" : "Documento abierto")
                .setView(A1BASES.A20_Informacion.vista(getActivity(), texto))
                .setCancelable(false)
                .setNeutralButton(conCambios ? "Descartar y abrir" : "Cerrar y abrir", (d, w) -> cambiar.run())
                .setNegativeButton("Cancelar", null);
        b.setPositiveButton(esperaOcupada ? "Pasar a Espera (reemplaza el " + enEspera + ")"
                : "Pasar a Espera ⇄", (d, w) -> {
            hacerBackupSilenciosoCanalD(A1_1_AyudanteBD.AREA_UPDATE_ESPERA);
            cambiar.run();
            actualizarVisibilidadBotonVerde();
        });
        b.show();
    }

    /** Compara la pantalla con la base: cuentas, valores, descripciones y fecha. */
    private boolean hayCambiosSinGuardar(String doc) {
        if (hayCambiosSinGuardar(doc, listaDocumento_ArrayLTT)) return true;
        try {
            A23_QueryResult<A3_2_TipoTransaccionesGetsYSets> r = a22QueryManager.queryTransactionsByDocument(doc);
            List<A3_2_TipoTransaccionesGetsYSets> bd = r != null ? r.getDatos() : null;
            Integer fechaBd = bd != null && !bd.isEmpty() ? bd.get(0).tipoT_8DateOfDocument_Integer : null;
            return dateInUpdateAssignedInCaledarView_Int != 0
                    && (fechaBd == null || dateInUpdateAssignedInCaledarView_Int != fechaBd);
        } catch (Exception e) {
            return true;
        }
    }

    /** Compara una lista de registros con la base (cuentas, valores y descripciones). */
    private boolean hayCambiosSinGuardar(String doc, List<A3_2_TipoTransaccionesGetsYSets> lista) {
        if (lista == null) return false;
        try {
            A23_QueryResult<A3_2_TipoTransaccionesGetsYSets> r = a22QueryManager.queryTransactionsByDocument(doc);
            List<A3_2_TipoTransaccionesGetsYSets> bd = r != null ? r.getDatos() : null;
            if (bd == null || bd.isEmpty()) return true;
            if (bd.size() != lista.size()) return true;
            List<String> enBd = new ArrayList<>(), enPantalla = new ArrayList<>();
            for (A3_2_TipoTransaccionesGetsYSets t : bd) enBd.add(firma(t));
            for (A3_2_TipoTransaccionesGetsYSets t : lista) enPantalla.add(firma(t));
            Collections.sort(enBd);
            Collections.sort(enPantalla);
            return !enBd.equals(enPantalla);
        } catch (Exception e) {
            Log.e("F1_CrudDocumento", "No se pudo comparar el documento " + doc + ": " + e.getMessage());
            return true; // ante la duda, proteger lo que hay en pantalla
        }
    }

    private static String firma(A3_2_TipoTransaccionesGetsYSets t) {
        return (t.tipoT_3Accout_String == null ? "" : t.tipoT_3Accout_String.trim()) + "|"
                + t.tipoT_5Value_Integer + "|"
                + (t.tipoT_6Description_String == null ? "" : t.tipoT_6Description_String.trim());
    }

    public void hacerBackupSilenciosoCanalD(int areaId) {
        // ✅ Registros primero — emula CSV_RECORDS
        A5_CacheManager.guardarRegistros(getContext(), areaId, listaDocumento_ArrayLTT);

        // ✅ Encabezado después — emula CSV_HEADER
        A5_CacheManager.guardarEncabezado(getContext(), areaId, buildEncabezado());

        actualizarBadgeCache();
    }

    void mostrarTooltipValidacion(String icono, String mensaje, int colorTexto, int colorFondo) {
        try {
            // Crear popup si no existe
            if (popupValidacion == null) {
                View popupView = LayoutInflater.from(getContext())
                        .inflate(R.layout.f1_2_popup_validacion_formato, null);

                popupValidacion = new PopupWindow(
                        popupView,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        false
                );
                popupValidacion.setElevation(10f);
                popupValidacion.setOutsideTouchable(true);
            }

            // Actualizar contenido
            View contentView = popupValidacion.getContentView();
            TextView tvIcono = contentView.findViewById(R.id.tvIconoPopup_XTv);
            TextView tvMensaje = contentView.findViewById(R.id.tvMensajePopup_XTv);

            tvIcono.setText(icono);
            tvMensaje.setText(mensaje);
            tvMensaje.setTextColor(colorTexto);
            contentView.setBackgroundColor(colorFondo);

            // Mostrar ARRIBA del campo de descripción
            if (!popupValidacion.isShowing()) {
                // Medir el popup para posicionarlo correctamente
                contentView.measure(
                        View.MeasureSpec.UNSPECIFIED,
                        View.MeasureSpec.UNSPECIFIED
                );

                int popupHeight = contentView.getMeasuredHeight();
                int yOffset = -(descripcion_XAtv.getHeight() + popupHeight + 8); // 8dp margen

                popupValidacion.showAsDropDown(descripcion_XAtv, 0, yOffset);
            } else {
                popupValidacion.update();
            }

        } catch (Exception e) {
            Log.e("ValidadorPopup", "Error mostrando tooltip: " + e.getMessage());
        }
    }
    void ocultarTooltipValidacion() {
        if (popupValidacion != null && popupValidacion.isShowing()) {
            popupValidacion.dismiss();
        }
    }

    /**
     * Captura el estado actual de vistas y lista en memoria.
     * Llamar SIEMPRE mientras las vistas estén activas (onPause, onChange, etc.)
     */
    public void actualizarSnapshot() {
        if (getView() == null) return; // vistas ya destruidas, no hacer nada
        encabezadoSnapshot = buildEncabezado();
        listaSnapshot = listaDocumento_ArrayLTT != null
                ? new ArrayList<>(listaDocumento_ArrayLTT)
                : new ArrayList<>();
    }
}
