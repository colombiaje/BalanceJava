package A1BASES;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import java.util.ArrayList;
import java.util.List;

/**
 * ⭐ (27-dic, Jorge) 📒 Auxiliar desde la conciliación: la misma consulta de F1/F2
 * (F3_2_VerItemTransaccion) dentro de una ventana que deja ver la conciliación por los lados.
 * Arriba, "Escribir cuenta" con autocompletar y ▾ (como en F1/F2), que arranca con la cuenta que
 * se concilia. El ✕ de la consulta cierra la ventana y se vuelve a la conciliación.
 */
public class A51_AuxiliarConciliacion extends DialogFragment {

    private static final String ARG_CUENTA = "cuenta";
    private int contenedorId;
    private boolean cambiando = false; // true mientras se reemplaza la consulta por otra cuenta

    public static void mostrar(androidx.fragment.app.FragmentActivity act, String cuenta) {
        A51_AuxiliarConciliacion f = new A51_AuxiliarConciliacion();
        Bundle b = new Bundle();
        b.putString(ARG_CUENTA, cuenta);
        f.setArguments(b);
        f.show(act.getSupportFragmentManager(), "auxiliar_conciliacion");
    }

    private List<String> cuentas(Context ctx) {
        List<String> l = new ArrayList<>();
        A1_1_AyudanteBD ay = new A1_1_AyudanteBD(ctx.getApplicationContext(), A1_1_AyudanteBD.balanceSqlite_String_PSF,
                null, A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        SQLiteDatabase db = ay.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT Cuenta FROM cuentas ORDER BY Cuenta COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                String n = c.getString(0);
                if (n != null && !n.trim().isEmpty()) l.add(n);
            }
        }
        return l;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        Context ctx = requireContext();
        float d = getResources().getDisplayMetrics().density;
        String cuenta = getArguments() != null ? getArguments().getString(ARG_CUENTA, "") : "";
        final List<String> lista = cuentas(ctx);

        LinearLayout raiz = new LinearLayout(ctx);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(0xFFFFFFFF);

        LinearLayout fila = new LinearLayout(ctx);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding((int) (10 * d), (int) (6 * d), (int) (10 * d), 0);
        AutoCompleteTextView escribir = new AutoCompleteTextView(ctx);
        escribir.setHint("Escribir cuenta");
        escribir.setThreshold(1);
        escribir.setSingleLine(true);
        escribir.setImeOptions(EditorInfo.IME_ACTION_DONE);
        escribir.setText(cuenta);
        escribir.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_dropdown_item_1line, lista));
        fila.addView(escribir, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button todas = new Button(ctx);
        todas.setText("▾");
        todas.setMinWidth(0);
        todas.setMinimumWidth(0);
        fila.addView(todas, new LinearLayout.LayoutParams((int) (48 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
        raiz.addView(fila);

        FrameLayout marco = new FrameLayout(ctx);
        contenedorId = View.generateViewId();
        marco.setId(contenedorId);
        raiz.addView(marco, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable[] elegir = new Runnable[1];
        elegir[0] = () -> {
            String n = escribir.getText().toString().trim();
            String exacta = null;
            for (String c : lista) if (c.equalsIgnoreCase(n)) { exacta = c; break; }
            if (exacta == null) {
                A47_Aviso.makeText(ctx, "Elige una cuenta de la lista", Toast.LENGTH_SHORT).show();
                return;
            }
            escribir.setText(exacta);
            escribir.dismissDropDown();
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(escribir.getWindowToken(), 0);
            cargar(exacta);
        };
        escribir.setOnItemClickListener((p, v, pos, id) -> elegir[0].run());
        escribir.setOnEditorActionListener((v, a, e) -> {
            elegir[0].run();
            return true;
        });
        todas.setOnClickListener(v -> {
            escribir.setText("");
            escribir.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_dropdown_item_1line, lista));
            escribir.showDropDown();
        });

        // El ✕ de la consulta la quita: si no fue por cambiar de cuenta, se cierra la ventana.
        getChildFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewDestroyed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                if (f instanceof B_FRAGMENTS.F3_2_VerItemTransaccion && !cambiando && isAdded()) {
                    dismissAllowingStateLoss();
                }
            }

            @Override
            public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f, @NonNull View v, @Nullable Bundle b) {
                if (f instanceof B_FRAGMENTS.F3_2_VerItemTransaccion) cambiando = false;
            }
        }, false);
        return raiz;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle s) {
        super.onViewCreated(view, s);
        if (s == null && getArguments() != null) cargar(getArguments().getString(ARG_CUENTA, ""));
    }

    private void cargar(String cuenta) {
        try {
            B_FRAGMENTS.F3_2_VerItemTransaccion f = new B_FRAGMENTS.F3_2_VerItemTransaccion();
            Bundle b = new Bundle();
            b.putString("keyAccount", cuenta);
            b.putBoolean("embebidaEnF2", true); // sin el margen superior pensado para F1
            f.setArguments(b);
            // si ya hay una consulta, su vista se destruye al reemplazarla: no es el ✕
            cambiando = getChildFragmentManager().findFragmentById(contenedorId) != null;
            getChildFragmentManager().beginTransaction().replace(contenedorId, f).commitAllowingStateLoss();
        } catch (Exception ex) {
            cambiando = false;
            A47_Aviso.makeText(requireContext(), "No se pudo abrir el auxiliar de " + cuenta, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        // (27-dic, build 247) La consulta tiene anchos fijos pensados para el ancho completo (al 90 %
        // se cortaban Saldo y los botones de ✓): va a todo el ancho, como en F1, y abajo, dejando a la
        // vista la parte de arriba de la conciliación (cuenta, corte, libros).
        if (getDialog() != null && getDialog().getWindow() != null) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            android.view.Window w = getDialog().getWindow();
            w.getDecorView().setPadding(0, 0, 0, 0);
            w.setLayout(dm.widthPixels, (int) (dm.heightPixels * 0.80));
            w.setGravity(Gravity.BOTTOM);
        }
    }
}
