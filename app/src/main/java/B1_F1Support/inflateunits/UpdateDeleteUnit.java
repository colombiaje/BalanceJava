package B1_F1Support.inflateunits;

import android.graphics.Color;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.jj.appbalancev31.R;

import B_FRAGMENTS.F1_CrudDocumento;

public class UpdateDeleteUnit {

    private final F1_CrudDocumento f1;

    public UpdateDeleteUnit(F1_CrudDocumento fragment) {
        this.f1 = fragment;
    }

    public void setup(View view) {
        inflateViews(view);
        loadInitialData();
        setupListeners();
        setupListaDocumentosPorFecha(view); // ⭐ 13-nov
    }

    private void inflateViews(View view) {
        f1.areaUpdateAndDelete_XGl                  = view.findViewById(R.id.areaUpdateAndDelete_XGl);
        f1.documentoABuscarParaEditar_XATv          = view.findViewById(R.id.documentoABuscarParaEditar_XATv);
        f1.dateInUpdate_XTv                         = view.findViewById(R.id.dateInUpdate_XTv);
        f1.limpiarDocumentoModificar_XChB           = view.findViewById(R.id.limpiarDocumentoModificar_XChB);
        f1.assignedOtherDateInUpdate_XChB           = view.findViewById(R.id.assignedOtherDateInUpdate_XChB);
        f1.numeroConsecutivoDocEnEdicion_XTv        = view.findViewById(R.id.numeroConsecutivoDocEnEdicion_XTv);
        f1.eliminaDocumento_XBt                     = view.findViewById(R.id.eliminaDocumento_XBt);

        // NOTE: changeOfDateInUpdate_XTv, EtiquetaFechaNueva_XTv y etiquetadateInUpdate_XTv
        // apuntan al mismo ID de layout — solo un inflate necesario, los otros son alias.
        f1.changeOfDateInUpdate_XTv = view.findViewById(R.id.changeOfDateInUpdate_XTv);
        f1.EtiquetaFechaNueva_XTv   = f1.changeOfDateInUpdate_XTv;  // alias
        f1.etiquetadateInUpdate_XTv = f1.changeOfDateInUpdate_XTv;  // alias
    }

    private void loadInitialData() {
        f1.dynamicQueryByDocumentinUpdate();
        f1.dynamicQuerySumByAccountAcordingToArgument();
        f1.dynamicQueryByAllAccountAz();
        f1.documentoABuscarParaEditar_XATv.setAdapter(f1.adapterConsecutivoDocAz);
    }

    private void setupListeners() {
        setupDocumentSearchItemClick();
        setupDocumentSearchTextWatcher();
        setupCopyPasteButton();
        setupDeleteDocumentButton();
        setupChangeDateCheckbox();
        setupConsecutivoClick();
    }

    // ⭐ NUEVO (13-nov, Jorge): botón 📅 → ventana de documentos (A25_ListaDocumentosDialogo).
    // ⭐ (14-nov, Jorge): el botón pasó a la barra de opciones (junto a las áreas y la calculadora)
    // y la ventana es el ÚNICO camino para elegir el documento de Edición: el número de F1 ya no
    // se escribe; al tocarlo también abre la ventana.
    private void setupListaDocumentosPorFecha(View view) {
        View boton = view.findViewById(R.id.listaDocumentosPorFecha_XBt);
        if (boton != null) {
            boton.setOnClickListener(v -> new A1BASES.A25_ListaDocumentosDialogo(f1).mostrar());
        }
        f1.documentoABuscarParaEditar_XATv.setFocusable(false);
        f1.documentoABuscarParaEditar_XATv.setFocusableInTouchMode(false);
        f1.documentoABuscarParaEditar_XATv.setCursorVisible(false);
        f1.documentoABuscarParaEditar_XATv.setOnClickListener(
                v -> new A1BASES.A25_ListaDocumentosDialogo(f1).mostrar());
    }

    // Selección de documento en el autocomplete
    private void setupDocumentSearchItemClick() {
        f1.documentoABuscarParaEditar_XATv.setOnItemClickListener(
                (adapterView, view, i, l) -> {
                    // ⭐ (14-nov): el control de cambios sin guardar se hace ANTES de cambiar el
                    // número (F1.antesDeCambiarDocumento: ventana 📅 y ↻); aquí solo se carga.
                    // NOTE: llamado dos veces — comportamiento original preservado
                    f1.colocarDocConsultadoEnListaItemDoc();
                    f1.colocarDocConsultadoEnListaItemDoc();
                    f1.sumarItemListaDocumento();
                    f1.actualizarSumasListado();
                    f1.controlACeroTotales_XTv.setText("" + f1.$netoT);
                    f1.ocultarTeclado();
                    f1.documentoABuscarParaEditar_XATv
                            .setBackgroundColor(Color.parseColor("#90E0D8"));
                });
    }

    // Escritura en el campo de búsqueda de documento
    private void setupDocumentSearchTextWatcher() {
        f1.documentoABuscarParaEditar_XATv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int currentLength = f1.documentoABuscarParaEditar_XATv.getText().length();

                f1.documentoABuscarParaEditar_XATv
                        .setBackgroundColor(Color.parseColor("#F4D7F5"));

                if (count > 0) {
                    if (f1.documentoABuscarParaEditar_XATv.getText().toString().isEmpty()) {
                        A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                "Falta el número del documento", Toast.LENGTH_LONG).show();
                        return;
                    }
                    f1.docABuscar_String =
                            f1.documentoABuscarParaEditar_XATv.getText().toString();
                    f1.setvisibleUpdateAndDeleteDespuesDeRecibirBundle();
                    f1.areaButtons_XLL.setVisibility(View.VISIBLE);
                }

                if (before > 0) {
                    f1.limpiarInformacionTemplateUpdateAlDisminuirCaracteres(currentLength);
                    boolean documentFound = f1.llamadaCursorUnDocumento != null
                            && f1.llamadaCursorUnDocumento.moveToNext();
                    f1.documentoABuscarParaEditar_XATv.setBackgroundColor(
                            documentFound
                                    ? Color.parseColor("#90E0D8")   // verde — encontrado
                                    : Color.parseColor("#FFC107")); // amarillo — no encontrado
                }

                f1.docABuscar_String =
                        f1.documentoABuscarParaEditar_XATv.getText().toString();

                /*boolean documentFound = f1.llamadaCursorUnDocumento != null
                        && f1.llamadaCursorUnDocumento.moveToNext();
                f1.documentoABuscarParaEditar_XATv.setBackgroundColor(
                        documentFound
                                ? Color.parseColor("#90E0D8")   // verde — encontrado
                                : Color.parseColor("#FFC107")); // amarillo — no encontrado*/
            }

            @Override public void afterTextChanged(Editable editable) {}
        });
    }

    // ⭐ REDISEÑO (11-nov, Jorge): el ↻ del número de documento usa el ciclo de A18_CicloCampo
    // (lleno → vacío → lo borrado → anterior), con memoria propia guardada en preferencias.
    // Antes compartía isCopyMode / copiedText con el buscador de cuenta y con la descripción de
    // Plantilla, y al pegar no cargaba el documento.
    //   Con número → carga el documento igual que al elegirlo de la lista.
    //   Vacío      → el TextWatcher del campo limpia el área, como al borrar a mano.
    private void setupCopyPasteButton() {
        if (f1.getContext() == null) return;
        final A1BASES.A18_CicloCampo ciclo = new A1BASES.A18_CicloCampo(f1.getContext(),
                "f1_documentoEdicion", f1.documentoABuscarParaEditar_XATv, texto -> {
                    f1.documentoABuscarParaEditar_XATv.dismissDropDown();
                    if (!TextUtils.isEmpty(texto)
                            && f1.documentoABuscarParaEditar_XATv.getOnItemClickListener() != null) {
                        f1.documentoABuscarParaEditar_XATv.getOnItemClickListener()
                                .onItemClick(null, null, 0, 0);
                    }
                });
        // ⭐ (14-nov): el ↻ también pasa por el control de cambios sin guardar.
        f1.limpiarDocumentoModificar_XChB.setOnClickListener(v ->
                f1.antesDeCambiarDocumento(null, ciclo::tocar));
        f1.limpiarDocumentoModificar_XChB.setOnLongClickListener(v -> {
            f1.antesDeCambiarDocumento(null, ciclo::tocarLargo);
            return true;
        });
    }

    // Botón eliminar documento — pide confirmación antes de borrar
    private void setupDeleteDocumentButton() {
        f1.eliminaDocumento_XBt.setOnClickListener(v -> {
            String docAEliminar = f1.documentoABuscarParaEditar_XATv.getText().toString();
            if (docAEliminar.isEmpty()) {
                A1BASES.A47_Aviso.makeText(f1.getActivity(),
                        "No hay documento seleccionado", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(f1.getActivity())
                    .setTitle("Eliminar Documento")
                    .setMessage("¿Está seguro de eliminar el documento " + docAEliminar + "?")
                    .setCancelable(false)
                    .setPositiveButton("Sí", (dialog, id) -> {
                        java.util.Map<Long, long[]> conciliadosAntes = // ⭐ (29-nov, fase 2)
                                A1BASES.A41_Conciliacion.fotoSaldosConciliados(f1.getActivity());
                        f1.a2operacionesBD = new A1BASES.A1_2_OperacionesBD(f1.getActivity());
                        f1.a2operacionesBD.eliminarTransacciones(docAEliminar);
                        // ⭐ NUEVO — fix (28-sep): este botón borraba de la BD pero nunca
                        // generaba el backup CSV completo (local + Drive), a diferencia de
                        // crear/modificar/plantilla, que sí lo hacen siempre a través del botón
                        // GUARDAR (ver F1_CrudDocumento.realizarOperacionesPostSeleccion()). Se
                        // agrega la misma llamada aquí para que el CSV quede al día también tras
                        // un borrado directo desde este botón.
                        f1.generarBackupCsvTransaccionesCrud();
                        f1.clearViewsValuesForInitializeCRUD();
                        f1.clearArrayListsCRUD();
                        f1.dynamicQueryByDocumentinUpdate();
                        A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                "Documento eliminado", Toast.LENGTH_SHORT).show();
                        // ⭐ (10-dic, Jorge) si era el registro de un vencimiento, su 📝 vuelve a pendiente
                        try {
                            A1BASES.A42_Vencimientos.actualizarIndicador(f1.getActivity());
                            A1BASES.A46_IndicadorConciliacion.actualizar(f1.getActivity());
                        } catch (Exception ignorada) { /* el borrado ya quedó hecho */ }
                        // ⭐ (29-nov) alarma de saldo conciliado y regreso a la conciliación
                        A1BASES.A41_Conciliacion.despuesDeGuardarEnF1(f1.getActivity(), conciliadosAntes);
                    })
                    .setNegativeButton("No", null)
                    .show();
        });
    }

    // Checkbox "cambiar fecha" — pide confirmación antes de abrir calendario
    private void setupChangeDateCheckbox() {
        f1.assignedOtherDateInUpdate_XChB.setOnClickListener(v -> {
            new AlertDialog.Builder(f1.getActivity())
                    .setTitle("La fecha inicial del Documento es: "
                            + f1.dateInUpdate_XTv.getText().toString())
                    .setMessage("¿ Desea cambiarla ?")
                    .setCancelable(false)
                    .setPositiveButton("Si", (dialog, id) -> {
                        f1.areaConciliacionYRegistro_XGl.setVisibility(View.GONE);
                        f1.areaCalendario_XGl.setVisibility(View.VISIBLE);
                    })
                    .setNegativeButton("No", (dialog, id) -> {
                        A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                "No se realizo el proceso", Toast.LENGTH_LONG).show();
                        f1.assignedOtherDateInUpdate_XChB.setChecked(false);
                    })
                    .show();
        });
    }

    // Click en el número consecutivo — carga ese documento directamente
    private void setupConsecutivoClick() {
        f1.numeroConsecutivoDocEnEdicion_XTv.setOnClickListener(v -> {
            f1.documentoABuscarParaEditar_XATv.setText(
                    f1.numeroConsecutivoDocEnEdicion_XTv.getText());
            Log.d("foco","aqui");
            // FIX: llamada duplicada real (antes solo se ejecutaba una vez pese a
            // que el comentario original decía "llamado dos veces") — se emula la
            // secuencia de setupDocumentSearchItemClick(), que sí calcula bien
            // Saldo 1 / Mov / Saldo 2.
            f1.colocarDocConsultadoEnListaItemDoc();
            f1.colocarDocConsultadoEnListaItemDoc();
            f1.sumarItemListaDocumento();
            f1.actualizarSumasListado();
            f1.controlACeroTotales_XTv.setText("" + f1.$netoT);

            // ✅ .equals() para comparar contenido, no referencia
            if (f1.documentoABuscarParaEditar_XATv.getText().toString()
                    .equals(f1.numeroConsecutivoDocEnEdicion_XTv.getText().toString())) {
                f1.documentoABuscarParaEditar_XATv
                             .setBackgroundColor(Color.parseColor("#90E0D8"));
            }

            // ✅ Cerrar lista desplegable
            f1.documentoABuscarParaEditar_XATv.dismissDropDown();

            f1.numeroConsecutivoDocEnEdicion_XTv.setFocusable(true);
            A1BASES.A47_Aviso.makeText(f1.getActivity(),
                    "Se edito el Documento", Toast.LENGTH_SHORT).show();
        });
    }
}