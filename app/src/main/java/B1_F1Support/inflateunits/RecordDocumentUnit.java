package B1_F1Support.inflateunits;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import com.jj.appbalancev31.R;

import java.util.ArrayList;

import B_FRAGMENTS.F1_CrudDocumento;
import D_ADAPTERS.D_F1_AdaptadorCrudDocumento;

public class RecordDocumentUnit {

    private final F1_CrudDocumento f1;

    public RecordDocumentUnit(F1_CrudDocumento fragment) {
        this.f1 = fragment;
    }

    public void setup(View view) {
        inflateViews(view);
        loadInitialData();
        setupListeners();
        // ⭐ (14-nov, Jorge): el botón ▾ junto a la cuenta abre la lista completa de cuentas (tocar
        // el campo vacío no se disparaba de forma fiable y además no se veía).
        View listaCuentas = view.findViewById(R.id.listaCuentas_XBt);
        if (listaCuentas != null) listaCuentas.setOnClickListener(v -> mostrarListaDeCuentas());
    }

    private void inflateViews(View view) {
        // Sub-área conciliación
        f1.areaConciliacion_XGl            = view.findViewById(R.id.areaConciliacion_XGl);
        f1.cuentaConciliacion_XSp          = view.findViewById(R.id.cuentaConciliacion_XSp);
        f1.saldoCuentaAconciliar_XTv       = view.findViewById(R.id.saldoCuentaAconciliar_XTv);
        f1.inputPhysicalVsAccounting_XEt   = view.findViewById(R.id.inputPhysicalVsAccounting_XEt);
        f1.diferenciaAConciliar_XTv        = view.findViewById(R.id.diferenciaAConciliar_XTv);

        // Sub-área registro
        f1.areaConciliacionYRegistro_XGl   = view.findViewById(R.id.areaConciliacionYRegistro_XGl);
        f1.valor_XEt                       = view.findViewById(R.id.valor_XEt);
        f1.signo_XSp                       = view.findViewById(R.id.signo_XSp);
        f1.descripcion_XAtv                = view.findViewById(R.id.descripcion_XAtv);
        f1.cuenta_XSp                      = view.findViewById(R.id.cuenta_XSp);
        f1.cuenta_XAtv                     = view.findViewById(R.id.cuenta_XAtv);
        f1.cuenta_XGL                      = view.findViewById(R.id.cuenta_XGL);
        f1.consecutivoItemRegistro_XTv     = view.findViewById(R.id.consecutivoItemRegistro_XTv);
        f1.seccion1HaceRegistrosItemsLista_XGl = view.findViewById(R.id.seccion1HaceRegistrosItemsLista_XGl);
        f1.seeAccountsXChB                 = view.findViewById(R.id.seeAccountsXChB);
        f1.limpiarCamposRegistro_XBt       = view.findViewById(R.id.limpiarCamposRegistro_XBt);

        // Botones pegar
        f1.pegarValor_XChB               = view.findViewById(R.id.pegarValor_XChB);
        f1.pegarValorAnterior_XChB       = view.findViewById(R.id.pegarValorAnterior_XChB);
        f1.pegarDescripcion_XChB         = view.findViewById(R.id.pegarDescripcion_XChB);
        f1.pegarDescripcionAnterior_XChB = view.findViewById(R.id.pegarDescripcionAnterior_XChB);
        f1.pegarCuentaSpinner_XChB       = view.findViewById(R.id.pegarCuentaSpinner_XChB);
        f1.pegarCuetaAnterior_XChB       = view.findViewById(R.id.pegarCuetaAnterior_XChB);
    }

    private void loadInitialData() {
        f1.configurarValidadorProrrateable();
        f1.dynamicQueryByDescriptionWithoutRepetition(f1.descripcion_XAtv);
        f1.dynamicQueryNameAzAllAccount(f1.cuenta_XAtv);
        f1.dynamicQueryNameAzAllAccount(f1.cuenta_XSp);

        // Construir spinner de signos: "", "+", "-"
        f1.signosAlRegistrar_ArrayString = new String[]{"", "+", "-"};
        f1.signos_ListString = new ArrayList<>();
        f1.signos_ListString.add("");
        f1.signos_ListString.add("+");
        f1.signos_ListString.add("-");

        ArrayAdapter<String> signosAdapter = new ArrayAdapter<>(
                f1.getActivity(),
                android.R.layout.simple_list_item_multiple_choice,
                f1.signosAlRegistrar_ArrayString);
        signosAdapter.notifyDataSetChanged();
        f1.signo_XSp.setAdapter(signosAdapter);
    }

    private void setupListeners() {
        setupConciliacionSpinner();
        setupPhysicalInputField();
        setupValorField();
        setupDescripcionField();
        setupCuentaAtvField();
        setupCuentaSpinner();
        setupSignoSpinner();
        setupPasteButtons();
        setupSeeAccountsCheckbox();
        setupClearRecordButton();
    }

    // Spinner de cuenta conciliable — muestra/oculta campos de saldo
    private void setupConciliacionSpinner() {
        f1.cuentaConciliacion_XSp.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view, int i, long l) {
                        String selected = f1.cuentaConciliacion_XSp.getSelectedItem().toString();

                        if (selected.isEmpty()) {
                            fondoConBorde(f1.cuentaConciliacion_XSp, "#F4D7F5");
                            return;
                        }

                        f1.dynamicQuerySumByAccountAcordingToArgument();
                        f1.dynamicQueryByAllAccountAz();
                        fondoConBorde(f1.cuentaConciliacion_XSp, "#1de9b6");
                        f1.cuentaConciliacion_XSp.setVisibility(View.VISIBLE);

                        // ⭐ NUEVO (29-oct, reportado por Jorge — bug previo, no de este patch):
                        // al cambiar de cuenta de conciliación, "Físico" se quedaba con el valor
                        // digitado para la cuenta ANTERIOR, que ya no corresponde a la recién
                        // elegida. Se limpia aquí (antes solo se limpiaba en la rama "No
                        // conciliar") — salvo mientras restoreBackups() está restaurando la
                        // cuenta desde la caché, donde el Físico restaurado SÍ corresponde a
                        // esta misma cuenta (ver F1_CrudDocumento.restaurandoConciliacion).
                        if (!f1.restaurandoConciliacion) {
                            // ⭐ (8-dic, build 195) este vaciado NO es "el usuario borró el
                            // Físico": no debe quitar la línea automática (en Editar borraba la
                            // ya guardada y el documento quedaba descuadrado, Estado 2 de Jorge)
                            f1.cambiandoCuentaConciliacion = true;
                            f1.inputPhysicalVsAccounting_XEt.setText("");
                            f1.cambiandoCuentaConciliacion = false;
                        }
                        // ⭐ (8-dic) con el Físico vacío no toca nada; si se está restaurando, ajusta
                        f1.recalcularLineaConciliacion(false);

                        if (selected.equals("1 No conciliar")) {
                            f1.saldoCuentaAconciliar_XTv.setVisibility(View.GONE);
                            f1.inputPhysicalVsAccounting_XEt.setVisibility(View.GONE);
                            f1.diferenciaAConciliar_XTv.setVisibility(View.GONE);
                        } else {
                            f1.digitarFisicoVsSaldoConciliacion(); // ⭐ (8-dic) Saldo coherente (en Editar, sin este documento)
                            f1.saldoCuentaAconciliar_XTv.setVisibility(View.VISIBLE);
                            f1.inputPhysicalVsAccounting_XEt.setVisibility(View.VISIBLE);
                            f1.diferenciaAConciliar_XTv.setVisibility(View.VISIBLE);
                            f1.$sAc = 0;
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {}
                });
    }

    // Campo físico vs contable — dispara cálculo de conciliación
    private void setupPhysicalInputField() {
        f1.inputPhysicalVsAccounting_XEt.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && keyCode == KeyEvent.KEYCODE_ENTER) {
                f1.recalcularConciliacionPendiente(); // ⭐ (8-dic) terminó de escribir
                f1.ocultarTeclado();
                return true;
            }
            return false;
        });

        f1.inputPhysicalVsAccounting_XEt.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                f1.recalcularConciliacionPendiente(); // ⭐ (8-dic) terminó de escribir
                f1.ocultarTeclado();
            }
        });

        f1.inputPhysicalVsAccounting_XEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // ⭐ (16-nov, Jorge): el color sigue al contenido, como en los demás campos (verde
                // con dato, lila vacío, con borde). Antes solo cambiaba al teclear 1 o 2 caracteres
                // y no al pegar desde la calculadora, ni cuando faltaba la cuenta a conciliar.
                fondoConBorde(f1.inputPhysicalVsAccounting_XEt, s.length() > 0 ? "#1de9b6" : "#F4D7F5");
                // ⭐ (8-dic, Jorge) la línea automática se ajusta en vivo: tras una pausa corta
                // (no hace falta saber cuál es el último dígito: siempre se corrige la misma línea)
                // ⭐ (20-dic, Jorge) solo lo que escribe el usuario (con el foco en Físico) cuenta
                // como "tocó el Físico" en Editar; una restauración del campo no.
                if (!f1.cambiandoCuentaConciliacion && f1.inputPhysicalVsAccounting_XEt.hasFocus()) {
                    f1.fisicoTocadoEnEdicion = true;
                }
                if (!f1.cambiandoCuentaConciliacion) f1.programarRecalculoConciliacion();
                if (count > 0 && count < 3) {
                    if (f1.cuentaConciliacion_XSp.getSelectedItem().toString().isEmpty()) {
                        A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                "Antes de comenzar debe elegir una cuenta de conciliacion",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    f1.digitarFisicoVsSaldoConciliacion();
                }
                if (count == 0) {
                    f1.digitarFisicoVsSaldoConciliacion();
                }
            }

            @Override public void afterTextChanged(Editable e) {}
        });

        f1.inputPhysicalVsAccounting_XEt.setOnLongClickListener(v -> {
            f1.mostrarCalculadora();
            return false;
        });

        f1.inputPhysicalVsAccounting_XEt.setOnClickListener(v ->
                f1.inputPhysicalVsAccounting_XEt.setText(
                        f1.valorRecibidoResultadoCalculadora_XTv.getText().toString()));
    }

    // Campo valor — actualiza sumas y conciliación en cada pulsación
    private void setupValorField() {
        f1.valor_XEt.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && keyCode == KeyEvent.KEYCODE_ENTER) {
                f1.ocultarTeclado();
                return true;
            }
            return false;
        });

        f1.valor_XEt.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                // ⭐ (14-nov, Jorge): ya no se oculta el teclado al recibir el foco; competía con
                // el toque del usuario y a veces salía y a veces no.
                // ⭐ (8-dic, Jorge) la línea automática de "A conciliar" ya no se crea aquí (causa
                // raíz del valor errado): ver B12.recalcularLineaConciliacion.
            }
        });

        f1.valor_XEt.setOnLongClickListener(v -> {
            f1.mostrarCalculadora();
            f1.valor_XEt.setText("?");
            return true;
        });

        f1.valor_XEt.setOnClickListener(v ->
                f1.valor_XEt.setText(
                        f1.valorRecibidoResultadoCalculadora_XTv.getText().toString()));

        f1.valor_XEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                try {
                    if (count > 0) {
                        f1.actualizarSumasListado();
                        f1.digitarFisicoVsSaldoConciliacion();
                        fondoConBorde(f1.valor_XEt, "#1de9b6");
                        // ⭐ (8-dic) sin primerRegistro…: ver B12.recalcularLineaConciliacion
                        f1.$quedaPorRegistrarConRegistroActual = 0;
                        f1.seeGridLAyoutAccount();
                    } else {
                        fondoConBorde(f1.valor_XEt, "#F4D7F5");
                        f1.seeGridLAyoutAccount();
                    }
                } catch (Exception e) {
                    Log.e("RecordDocumentUnit", "Error in valor TextWatcher", e);
                }
            }

            @Override public void afterTextChanged(Editable e) {}
        });
    }

    // Campo descripción — actualiza color y guarda valor anterior para pegar
    private void setupDescripcionField() {
        f1.dynamicQueryByDescriptionWithoutRepetition(f1.descripcion_XAtv);

        f1.descripcion_XAtv.setOnItemClickListener(
                (parent, view, i, l) -> f1.ocultarTeclado());

        f1.descripcion_XAtv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (count > 0) {
                    fondoConBorde(f1.descripcion_XAtv, "#1de9b6");
                    // ⭐ (11-nov, Jorge): ya no se captura aquí copiarValorAnterior_String ni
                    // copiarSigno_String. Al escribir la descripción del registro NUEVO el valor
                    // todavía está vacío, así que se borraba el valor del registro anterior y el
                    // ↻ de Valor no lo recordaba. Ahora lo guarda B12 al agregar cada registro.
                    f1.seeGridLAyoutAccount();
                } else {
                    fondoConBorde(f1.descripcion_XAtv, "#F4D7F5");
                    f1.seeGridLAyoutAccount();
                }
            }

            @Override public void afterTextChanged(Editable e) {}
        });
    }

    // Campo cuenta autocomplete — sincroniza con spinner
    private void setupCuentaAtvField() {
        // ⭐ (14-nov, Jorge): el spinner de cuentas se ocultó. El autocomplete sigue sugiriendo
        // mientras se escribe (lo principal) y, además, con el campo vacío, al tocarlo despliega
        // la lista COMPLETA de cuentas, para quien no recuerda el nombre o no conoce el plan de
        // cuentas (la ayuda está en el hint: "Cuenta ▾ toca: lista").
        f1.cuenta_XAtv.setOnFocusChangeListener(
                (v, hasFocus) -> { if (!hasFocus) f1.ocultarTeclado(); });


        f1.cuenta_XAtv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (count > 0) {
                    fondoConBorde(f1.cuenta_XAtv, "#1de9b6");
                    // ⭐ (11-nov): ya no se captura aquí copiarDesripcionAnterior_String (lo guarda
                    // B12 al agregar el registro); aquí pisaba el anterior con el del registro nuevo.
                } else {
                    fondoConBorde(f1.cuenta_XAtv, "#F4D7F5"); // ⭐ (16-nov, Jorge) vacía: el mismo lila de los demás campos
                }
            }

            @Override public void afterTextChanged(Editable e) {}
        });

        // ⭐ REORDEN UX — v16 (1-oct, a pedido de Jorge): el orden de digitación pasa de
        // (valor, descripción, signo, cuenta) a (descripción, cuenta, valor, signo). La razón:
        // con cuenta al final (orden viejo), el formulario no sabía si una cuenta manejaba
        // inventario hasta DESPUÉS de que el usuario ya hubiera escrito valor — pero en
        // inventario, el valor correcto depende del cálculo de costeo (artículo/unidades/saldo),
        // que solo existe DESPUÉS de conocer la cuenta. Con cuenta en la posición 2, el
        // formulario ya sabe si hay inventario ANTES de pedir valor, así que para esas cuentas
        // el usuario nunca escribe valor a mano — lo llena el diálogo (ver
        // B12_DocumentPersistence.mostrarDialogoRegistroInventario, que ahora también fija el
        // signo y agrega el ítem directamente al confirmar, sin pasar por el spinner de signo).
        // Por eso esta validación, que antes exigía valor+signo+descripción (los 3 campos que
        // en el orden viejo ya estaban llenos al llegar aquí), ahora solo exige descripción —
        // valor y signo todavía no se han digitado en el orden nuevo.
        f1.cuenta_XAtv.setOnItemClickListener((parent, view, i, l) -> seleccionarCuentaDesdeTexto());
    }

    // ⭐ FIX — v16 (reportado por Jorge: "elimino un registro de inventario y al volver a
    // crearlo no muestra el diálogo"): esta lógica vivía SOLO dentro del onItemClickListener de
    // arriba, que únicamente se dispara al tocar un ítem de la lista desplegable del
    // AutoCompleteTextView. Los botones "pegar cuenta anterior" (setupPasteButtons más abajo)
    // solo hacían cuenta_XAtv.setText(...) — nunca llamaban a cuenta_XSp.setSelection(...), así
    // que cuenta_XSp.onItemSelected() (el disparador real de
    // B12_DocumentPersistence.losDemasRegistrosAListaDocumento(), que es quien detecta si la
    // cuenta maneja inventario y abre el diálogo) nunca se ejecutaba. Resultado: al reusar la
    // misma cuenta con el botón de pegar (el camino más natural justo después de eliminar y
    // volver a registrar), el diálogo de inventario nunca se abría — sin crash ni mensaje de
    // error, simplemente no pasaba nada hasta que el usuario llegaba a signo y recibía el aviso
    // defensivo de confirmarRegistroAlElegirSigno() ("maneja inventario — completa el
    // diálogo..."). Se extrae aquí para que CUALQUIER forma de fijar cuenta_XAtv (clic en la
    // lista, o cualquiera de los botones de pegar) dispare la misma resolución.
    /** ▾: ventana con todas las cuentas; la elegida se captura igual que en el autocomplete. */
    private void mostrarListaDeCuentas() {
        if (f1.getActivity() == null || f1.accountAllAz_List == null) return;
        java.util.List<String> cuentas = new java.util.ArrayList<>();
        for (Object o : f1.accountAllAz_List) {
            String c = String.valueOf(o);
            if (!c.trim().isEmpty()) cuentas.add(c);
        }
        if (cuentas.isEmpty()) return;
        f1.ocultarTeclado();
        new androidx.appcompat.app.AlertDialog.Builder(f1.getActivity())
                .setTitle("Cuentas (" + cuentas.size() + ")")
                .setItems(cuentas.toArray(new String[0]), (d, i) -> {
                    f1.cuenta_XAtv.setText(cuentas.get(i));
                    f1.cuenta_XAtv.dismissDropDown();
                    seleccionarCuentaDesdeTexto();
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void seleccionarCuentaDesdeTexto() {
        // ⭐ (14-nov): elegida por el usuario → al registrarla se abre la lista del signo.
        f1.abrirSignoTrasCuenta = true;
        if (f1.descripcion_XAtv.getText().toString().isEmpty()) {
            f1.cuenta_XSp.setSelection(0);
            A1BASES.A47_Aviso.makeText(f1.getActivity(), "Falta la descripcion", Toast.LENGTH_SHORT).show();
        } else {
            int idx = f1.accountAllAz_List.indexOf(f1.cuenta_XAtv.getText().toString());
            if (idx >= 0 && idx == f1.cuenta_XSp.getSelectedItemPosition()
                    && f1.cuenta_XSp.getOnItemSelectedListener() != null) {
                // ⭐ (10-dic, Jorge) Android no avisa si se elige la misma cuenta que ya estaba:
                // sin esto no se registraba la cuenta ni se abría el diálogo de inventario.
                f1.cuenta_XSp.getOnItemSelectedListener().onItemSelected(f1.cuenta_XSp, null, idx, idx);
            } else {
                f1.cuenta_XSp.setSelection(idx);
            }
        }
    }

    // Spinner cuenta — agrega item al documento al seleccionar cuenta
    private void setupCuentaSpinner() {
        f1.cuenta_XSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int i, long l) {
                String selected = f1.cuenta_XSp.getSelectedItem().toString();

                if (f1.enModoModificacion) {
                    try {
                        f1.digitarFisicoVsSaldoConciliacion();
                        f1.copiarValorAnterior_String = f1.valor_XEt.getText().toString();
                        f1.copiarSigno_String = f1.signo_XSp.getSelectedItem().toString();
                        f1.copiarDesripcionAnterior_String =
                                f1.descripcion_XAtv.getText().toString();
                        // ⭐ (14-nov, Jorge): el autocomplete ya no se oculta en modificación.
                        f1.cuenta_XSp.setBackgroundColor(selected.isEmpty()
                                ? Color.parseColor("#F4D7F5")
                                : Color.parseColor("#1de9b6"));
                        A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                "Modo modificacion", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Log.e("RecordDocumentUnit", "Error in modification mode", e);
                    }
                } else {
                    f1.cuenta_XAtv.setVisibility(View.VISIBLE);
                    f1.cuenta_XSp.setBackgroundColor(selected.isEmpty()
                            ? Color.parseColor("#F4D7F5")
                            : Color.parseColor("#1de9b6"));

                    if (!selected.isEmpty()) {
                        // ⭐ REORDEN UX — v16: ya NO se captura aquí copiarValorAnterior_String
                        // ni copiarSigno_String — con el orden nuevo, valor y signo todavía
                        // están vacíos en este punto (se digitan DESPUÉS de cuenta), así que
                        // capturarlos aquí copiaría cadenas vacías y rompería el botón "pegar
                        // valor/signo anterior". Esa captura se mueve a
                        // setupSignoSpinner(), que es ahora el disparador real del registro
                        // (ver el comentario de clase ahí). copiarDesripcionAnterior_String
                        // sí sigue teniendo sentido aquí: descripción ya se digitó antes.
                        // ⭐ (11-nov, Jorge): ya no se capturan aquí la descripción ni la cuenta
                        // "anteriores": eran las del registro NUEVO y el ↻ de Cuenta perdía la del
                        // registro anterior. Las guarda B12 al agregar cada registro.
                        f1.losDemasRegistrosAListaDocumento();
                        f1.digitarFisicoVsSaldoConciliacion();
                        f1.ocultarTeclado();
                        // ⭐ (14-nov, Jorge): pasar al signo, solo si la cuenta la eligió el
                        // usuario (no en restauraciones) y no maneja inventario (su diálogo
                        // ya fija el signo).
                        boolean conInventario = f1.atributosCuenta_ArrayS != null
                                && f1.atributosCuenta_ArrayS.length > 8
                                && "1".equals(f1.atributosCuenta_ArrayS[8]);
                        if (f1.abrirSignoTrasCuenta && !conInventario
                                && f1.signo_XSp.getSelectedItemPosition() <= 0) {
                            f1.signo_XSp.postDelayed(() -> {
                                if (f1.signo_XSp.isShown()) f1.signo_XSp.performClick();
                            }, 250);
                        }
                    }
                }
                f1.abrirSignoTrasCuenta = false;
                f1.digitarFisicoVsSaldoConciliacion();
                f1.sumarItemListaDocumento();
                f1.actualizarSumasListado();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    // Spinner signo (+/-) — refresca adaptador al seleccionar
    // ⭐ REORDEN UX — v16 (1-oct): signo pasa a ser la ÚLTIMA casilla del nuevo orden de
    // digitación (descripción, cuenta, valor, signo) y toma el rol de "disparador" que agrega
    // el ítem a la lista — rol que antes cumplía la selección de cuenta (ver el comentario de
    // clase en B12_DocumentPersistence.losDemasRegistrosAListaDocumento()). Para una cuenta con
    // inventario, el ítem ya quedó agregado al confirmar el diálogo (que también fija valor y
    // signo) al elegir cuenta — en ese caso el formulario ya está limpio cuando el usuario
    // llega a signo para el ítem SIGUIENTE, así que este disparador no hace nada indebido.
    private void setupSignoSpinner() {
        f1.signo_XSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                String selected = f1.signo_XSp.getSelectedItem().toString();
                if (selected.isEmpty()) {
                    f1.signo_XSp.setBackgroundTintList(
                            ColorStateList.valueOf(Color.parseColor("#F4D7F5")));
                    f1.seeGridLAyoutAccount();
                    return;
                }
                f1.ocultarTeclado();
                f1.conexionListDocumentForGeneralWithListView_Adaptador1_TipoT =
                        new D_F1_AdaptadorCrudDocumento(
                                f1.getActivity(), f1.listaDocumento_ArrayLTT, null);
                f1.conexionListDocumentForGeneralWithListView_Adaptador1_TipoT.notifyDataSetChanged();
                f1.listaDocumento_XLv.setAdapter(
                        f1.conexionListDocumentForGeneralWithListView_Adaptador1_TipoT);
                f1.signo_XSp.setBackgroundTintList(
                        ColorStateList.valueOf(Color.parseColor("#1de9b6")));
                f1.seeGridLAyoutAccount();

                if (!f1.enModoModificacion) {
                    // ⭐ REORDEN UX — v16: captura para los botones "pegar valor/signo
                    // anterior" — se mueve aquí desde setupCuentaSpinner() porque ahora es
                    // este el punto donde valor y signo ya están realmente digitados (ver el
                    // comentario ahí). Se captura ANTES de confirmar el registro, porque
                    // confirmarRegistroAlElegirSigno() termina limpiando estos campos.
                    f1.copiarSigno_String = selected;
                    f1.confirmarRegistroAlElegirSigno();
                    f1.digitarFisicoVsSaldoConciliacion();
                    f1.renumerarItemsListaDocumento();
                    f1.sumarItemListaDocumento();
                    f1.actualizarSumasListado();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    // ⭐ REDISEÑO (11-nov, Jorge): un solo botón ↻ por campo (Valor, Descripción, Cuenta), cada
    // uno con su propia memoria. Antes había dos botones por campo: ↻ compartía UNA sola memoria
    // y un solo interruptor entre los tres campos (borrar en Descripción y pegar en Valor ponía
    // la descripción en el valor), y la flecha roja "anterior" pegaba siempre vacío porque esa
    // memoria nunca se llenaba.
    //   Toque corto → rota: lleno → vacío → lo borrado → registro anterior → vacío → …
    //                 (variante circular, 11-nov; antes: borrar / recuperar).
    //   Toque largo → atajo: pone siempre lo del registro anterior.
    // El "registro anterior" se guarda en B12_DocumentPersistence.agregarItemAListaYRefrescarUI().
    private void setupPasteButtons() {
        f1.cargarMemoriaRegistro();
        configurarBotonMemoria(f1.pegarValor_XChB, f1.valor_XEt,
                () -> f1.copiarValorAnterior_String, false);
        configurarBotonMemoria(f1.pegarDescripcion_XChB, f1.descripcion_XAtv,
                () -> f1.copiarDesripcionAnterior_String, false);
        configurarBotonMemoria(f1.pegarCuentaSpinner_XChB, f1.cuenta_XAtv,
                () -> f1.copiarCuentaSpinnerAnterior_String, true);
    }

    private interface Fuente { String valor(); }

    private void configurarBotonMemoria(android.widget.Button boton, TextView campo,
                                        Fuente anterior, boolean esCuenta) {
        if (boton == null || campo == null) return;
        // ⭐ VARIANTE CIRCULAR (11-nov, Jorge): el toque corto rota por los estados
        //   lleno (lo que escribió el usuario) → vacío → lo borrado → registro anterior → vacío → …
        // Si el usuario escribe a mano en medio del ciclo, lo escrito pasa a ser el nuevo "lleno".
        // Los pasos que no aplican (no hay nada borrado, o es igual al registro anterior) se saltan.
        boton.setOnClickListener(v -> {
            int id = campo.getId();
            String actual = campo.getText().toString();
            String esperado = f1.textoCicloPorCampo.get(id);
            boolean enCiclo = esperado != null && esperado.equals(actual);
            String borrado = f1.borradoPorCampo.get(id);
            String previo = anterior.valor();

            if (!enCiclo && !TextUtils.isEmpty(actual)) {
                f1.borradoPorCampo.put(id, actual);                       // lleno → vacío
                ponerCiclo(campo, "", esCuenta, "Vacío");
                return;
            }
            boolean hayBorrado = !TextUtils.isEmpty(borrado);
            boolean hayPrevio = !TextUtils.isEmpty(previo) && !previo.equals(borrado);
            if (TextUtils.isEmpty(actual)) {                               // vacío → borrado / anterior
                if (hayBorrado) ponerCiclo(campo, borrado, esCuenta, "Lo borrado");
                else if (hayPrevio) ponerCiclo(campo, previo, esCuenta, "Registro anterior");
                else avisar("No hay nada que recuperar");
            } else if (hayBorrado && actual.equals(borrado) && hayPrevio) { // borrado → anterior
                ponerCiclo(campo, previo, esCuenta, "Registro anterior");
            } else {                                                       // anterior → vacío
                ponerCiclo(campo, "", esCuenta, "Vacío");
            }
        });
        boton.setOnLongClickListener(v -> {
            String previo = anterior.valor();
            if (TextUtils.isEmpty(previo)) {
                avisar("Aún no hay registro anterior");
            } else {
                String actual = campo.getText().toString();
                if (!TextUtils.isEmpty(actual) && !actual.equals(previo)) {
                    f1.borradoPorCampo.put(campo.getId(), actual);
                }
                ponerCiclo(campo, previo, esCuenta, "Registro anterior"); // atajo al registro anterior
            }
            return true;
        });
    }

    private void ponerCiclo(TextView campo, String texto, boolean esCuenta, String aviso) {
        f1.textoCicloPorCampo.put(campo.getId(), texto);
        if (TextUtils.isEmpty(texto)) campo.setText("");
        else poner(campo, texto, esCuenta);
        f1.guardarMemoriaRegistro();
        avisar(aviso);
    }

    private void poner(TextView campo, String texto, boolean esCuenta) {
        campo.setText(texto);
        if (campo instanceof android.widget.EditText) {
            ((android.widget.EditText) campo).setSelection(texto.length());
        }
        // Igual que antes: al pegar una cuenta también se selecciona en cuenta_XSp, para que el
        // registro (y la detección de inventario) se disparen.
        if (esCuenta) seleccionarCuentaDesdeTexto();
    }

    private void avisar(String texto) {
        if (f1.getActivity() != null) {
            A1BASES.A47_Aviso.makeText(f1.getActivity(), texto, android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    // Checkbox ver cuentas
    private void setupSeeAccountsCheckbox() {
        f1.seeAccountsXChB.setOnClickListener(v ->
                f1.seeAccountsDialogFragment(f1.seeAccountsXChB.isChecked()));
    }

    // Botón limpiar campos de registro
    private void setupClearRecordButton() {
        f1.limpiarCamposRegistro_XBt.setOnClickListener(v -> {
            f1.clearViewValuesAreaRecords();
            f1.ocultarTeclado();
        });
    }

    /**
     * ⭐ NUEVO (14-nov, Jorge): cambia el relleno del campo (turquesa con dato, lila vacío)
     * conservando el borde fino azul rey de bg_campo_registro; setBackgroundColor lo borraba.
     */
    private static void fondoConBorde(android.view.View campo, String color) {
        android.graphics.drawable.GradientDrawable fondo = new android.graphics.drawable.GradientDrawable();
        float d = campo.getResources().getDisplayMetrics().density;
        fondo.setCornerRadius(6 * d);
        fondo.setStroke(Math.max(1, Math.round(d)), Color.parseColor("#1F3FA6"));
        fondo.setColor(Color.parseColor(color));
        campo.setBackground(fondo);
    }
}