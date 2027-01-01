package B1_F1Support.inflateunits;

import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.jj.appbalancev31.R;

import A1BASES.A3_2_TipoTransaccionesGetsYSets;
import A2QueryBD.A23_QueryResult;
import B_FRAGMENTS.F1_CrudDocumento;

public class SeeDocumentUnit {

    private final F1_CrudDocumento f1;

    public SeeDocumentUnit(F1_CrudDocumento fragment) {
        this.f1 = fragment;
    }

    public void setup(View view) {
        inflateViews(view);
        setupListeners();
    }

    private void inflateViews(View view) {
        f1.areaDocumento_XGl               = view.findViewById(R.id.areaDocumento_XGl);
        f1.envolventeEncabezadoItemLista_XLl = view.findViewById(R.id.envolventeEncabezadoItemLista_XLl);
        f1.listaDocumento_XLv              = view.findViewById(R.id.listaDocumento_XLv);
    }

    private void setupListeners() {
        setupListLongClick();
    }

    // Long press en ítem → diálogo: Modificar o Eliminar
    private void setupListLongClick() {
        f1.listaDocumento_XLv.setOnItemLongClickListener(
                (adapterView, view, position, l) -> {
                    new AlertDialog.Builder(f1.getContext())
                            .setTitle("¿ Que hacer con el registro de la lista ?:")
                            .setIcon(R.drawable.bg_white_square)
                            .setItems(
                                    new String[]{"Modificar", "Eliminar"},
                                    (dialog, which) -> handleItemAction(which, position))
                            .setNegativeButton("Ninguna accion", (dialog, id) ->
                                    A1BASES.A47_Aviso.makeText(f1.getActivity(),
                                            "Accion cancelada", Toast.LENGTH_LONG).show())
                            .show();
                    return false;
                });
    }

    /**
     * ⭐ (10-dic, Jorge) Líneas de un ajuste automático de costo de inventario (⚖) ya guardado:
     * su valor es la diferencia entre el saldo contable y el costo del inventario el día del
     * ajuste. Misma regla que los artículos: si el ajuste es lo último de su cuenta con
     * inventario, se puede modificar o eliminar tras un aviso (cambiar el valor puede dejar la
     * cuenta sin cuadrar); si hay movimientos posteriores, se rehúsa.
     * @return true si la acción queda en manos del diálogo (no seguir).
     */
    private boolean controlarAjusteCosto(int action, int position) {
        if (position < 0 || position >= f1.listaDocumento_ArrayLTT.size()) return false;
        A3_2_TipoTransaccionesGetsYSets it = f1.listaDocumento_ArrayLTT.get(position);
        String d = it.tipoTget_6DescripcionMetodoEnA5();
        Long tid = it.tipoTget_15TransaccionIdMetodoEnA5();
        if (d == null || !d.startsWith(A1BASES.A12_InventarioHelper.AJUSTE_COSTO) || tid == null) return false;
        if (action == 0) { // ⭐ (10-dic, Jorge) un ajuste no se modifica: mensaje breve
            new AlertDialog.Builder(f1.getContext())
                    .setTitle("⚖ Es un ajuste automático")
                    .setMessage("No se puede modificar. Solo se modifica el último movimiento de inventario "
                            + "guardado (artículo y unidades).")
                    .setPositiveButton("Entendido", null).show();
            return true;
        }
        String doc = it.tipoTget_1DocumentoMetodoEnA5();
        if (!f1.persistence.ajusteCostoEsUltimo(doc == null ? "" : doc.trim(), tid)) {
            new AlertDialog.Builder(f1.getContext())
                    .setTitle("⚖ Ajuste de costo no editable")
                    .setMessage("Después de este ajuste hay movimientos de inventario de la misma cuenta: cambiarlo "
                            + "alteraría valores ya usados. Solo se puede modificar o eliminar lo último de cada cuenta.")
                    .setPositiveButton("Entendido", null).show();
            return true;
        }
        new AlertDialog.Builder(f1.getContext())
                .setTitle("⚖ Ajuste automático de costo")
                .setMessage("Si lo eliminas, la cuenta vuelve a mostrar la diferencia con el inventario; "
                        + "puedes crear el ajuste de nuevo desde ⚖.")
                .setPositiveButton("Eliminar de todos modos",
                        (dd, w) -> ejecutarAccion(action, position))
                .setNegativeButton("Cancelar", null).show();
        return true;
    }

    private void handleItemAction(int action, int position) {
        if (controlarAjusteCosto(action, position)) return;
        ejecutarAccion(action, position);
    }

    private void ejecutarAccion(int action, int position) {
        switch (action) {
            case 0: // Modificar
                // ⭐ NUEVO — combinado A.1/B.a (pedido de Jorge): un ítem de una cuenta con
                // inventario no sabe editarse con el flujo inline de abajo (ver el bloqueo
                // explícito que ya existía en B12_DocumentPersistence.guardarModificacion) — se
                // redirige al diálogo de inventario, ahora en modo edición.
                A3_2_TipoTransaccionesGetsYSets itemAModificar =
                        f1.listaDocumento_ArrayLTT.get(position);
                if (itemAModificar.tipoTget_19ItemInventarioIdMetodoEnA5() != null) {
                    iniciarModificacionItemInventario(itemAModificar, position);
                    break;
                }

                // Edición inline de siempre, para ítems que no son de inventario.
                updateConsecutivoLabel(position);
                loadItemIntoFields(position);
                f1.iniciarModoModificacion(position);
                f1.digitarFisicoVsSaldoConciliacion();
                f1.actualizarTotales();
                f1.actualizarListView();
                ensureFabVisible();
                break;

            case 1: // Eliminar
                // ⭐ NUEVO (1-oct, pedido de Jorge): un ítem de inventario YA GUARDADO solo se
                // puede eliminar si sigue siendo el movimiento MÁS RECIENTE de su artículo —
                // mismo criterio y mismo motivo que para "Modificar" (ver
                // iniciarModificacionItemInventario / rehusarSiNoEsElUltimo más abajo): borrarlo
                // y no volver a crearlo dejaría huecos en la numeración pero NO en el costo de
                // movimientos posteriores (que no dependen de que esta fila exista), así que en
                // ese caso SÍ es seguro.
                A3_2_TipoTransaccionesGetsYSets itemAEliminar =
                        f1.listaDocumento_ArrayLTT.get(position);
                if (itemAEliminar.tipoTget_19ItemInventarioIdMetodoEnA5() != null
                        && itemAEliminar.tipoTget_15TransaccionIdMetodoEnA5() != null
                        && rehusarSiNoEsElUltimo(itemAEliminar, "eliminar")) {
                    break;
                }
                f1.guardarParaDeshacer(); // ⭐ (14-nov, Jorge) copia antes de eliminar
                f1.listaDocumento_ArrayLTT.remove(position);
                f1.renumerarItemsListaDocumento();
                f1.procesarActualizacionCompleta();
                f1.ofrecerDeshacer("Ítem eliminado");
                break;
        }
    }

    // ⭐ NUEVO — combinado A.1/B.a (pedido de Jorge): abre el diálogo de inventario en modo
    // edición para el ítem seleccionado.
    // ⭐ CAMBIO (1-oct, pedido de Jorge): un ítem YA GUARDADO en la base de datos (documento
    // reabierto con "Editar documento") ya no se rehúsa SIEMPRE — se permite editarlo cuando
    // sigue siendo el movimiento MÁS RECIENTE de su artículo (ver rehusarSiNoEsElUltimo), que es
    // el único caso en el que reescribirlo es seguro (ver el comentario completo en
    // B12_DocumentPersistence.bloqueadoPorCuentaConInventario() / A12_InventarioHelper.
    // esUltimoMovimiento). Si NO lo es, se sigue rehusando con un mensaje claro.
    private void iniciarModificacionItemInventario(A3_2_TipoTransaccionesGetsYSets item, int position) {
        if (item.tipoTget_15TransaccionIdMetodoEnA5() != null
                && rehusarSiNoEsElUltimo(item, "editar")) {
            return;
        }

        String cuenta = item.tipoTget_3CuentaMetodoEnA5();
        A23_QueryResult<String[]> obtenerAtributo = f1.a22QueryManager.queryAttributesByAccount(cuenta);
        if (obtenerAtributo == null
                || obtenerAtributo.getAtributosCuenta() == null
                || obtenerAtributo.getAtributosCuenta().length == 0) {
            A1BASES.A47_Aviso.makeText(f1.getActivity(), "Cuenta no encontrada: " + cuenta, Toast.LENGTH_SHORT).show();
            return;
        }

        f1.persistence.mostrarDialogoRegistroInventarioParaEditar(
                cuenta, obtenerAtributo.getAtributosCuenta(), position);
    }

    // ⭐ NUEVO (1-oct, pedido de Jorge): true (y muestra el aviso) si este ítem de inventario ya
    // guardado NO es el movimiento más reciente de su artículo — en ese caso, ni editarlo ni
    // eliminarlo es seguro (ver el comentario de clase de bloqueadoPorCuentaConInventario). Si SÍ
    // lo es, no muestra nada y devuelve false — quien llama continúa con la acción (editar o
    // eliminar) con normalidad.
    private boolean rehusarSiNoEsElUltimo(A3_2_TipoTransaccionesGetsYSets item, String accion) {
        boolean esUltimo = f1.persistence.esUltimoMovimientoDeInventario(
                item.tipoTget_19ItemInventarioIdMetodoEnA5(),
                item.tipoTget_15TransaccionIdMetodoEnA5());
        if (esUltimo) {
            return false;
        }
        new AlertDialog.Builder(f1.getContext())
                .setTitle("Movimiento de inventario no editable")
                .setMessage("Este movimiento de inventario ya no es el más reciente de su " +
                        "artículo — hay registros posteriores cuyo costo promedio depende de " +
                        "este. Por ahora solo se puede " + accion + " el movimiento MÁS RECIENTE " +
                        "de cada artículo.")
                .setPositiveButton("Entendido", null)
                .setCancelable(true)
                .show();
        return true;
    }

    // Actualiza etiqueta de posición (ej. "Item: 2/5")
    private void updateConsecutivoLabel(int position) {
        if (!f1.listaDocumento_ArrayLTT.isEmpty()) {
            f1.consecutivoItemRegistro_XTv.setText(
                    "Item:\n"
                            + f1.listaDocumento_ArrayLTT.get(position).tipoT_2DocumentItems_String
                            + "/" + f1.listaDocumento_ArrayLTT.size());
        } else {
            f1.consecutivoItemRegistro_XTv.setText("0/0");
        }
        f1.consecutivoRegistroAModificar_StringStatic =
                f1.listaDocumento_ArrayLTT.get(position).tipoT_2DocumentItems_String;
    }

    // Popula los campos de entrada con los datos del ítem seleccionado
    private void loadItemIntoFields(int position) {
        int valor = f1.listaDocumento_ArrayLTT.get(position).tipoT_5Value_Integer;
        f1.valor_XEt.setText(A1BASES.A54_Dinero.editable(Math.abs(valor)));

        f1.signo_XSp.setSelection(
                f1.signos_ListString.indexOf(
                        f1.listaDocumento_ArrayLTT.get(position).tipoT_4Sign_String));
        f1.descripcion_XAtv.setText(
                f1.listaDocumento_ArrayLTT.get(position).tipoT_6Description_String);
        f1.cuenta_XSp.setSelection(
                f1.accountAllAz_List.indexOf(
                        f1.listaDocumento_ArrayLTT.get(position).tipoT_3Accout_String));
    }

    // Garantiza que el FAB sea visible al entrar en modo modificación
    // ⭐ (14-nov): ya no hay botón flotante; se muestra la fila "💾 Guardar ítem / ✕".
    private void ensureFabVisible() {
        f1.actualizarUIModificacion();
    }
}