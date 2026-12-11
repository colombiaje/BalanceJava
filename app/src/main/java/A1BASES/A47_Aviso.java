package A1BASES;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;

/**
 * ⭐ (10-dic, Jorge) Mensajes breves ARRIBA de la pantalla, en lugar del Toast de Android, que
 * sale abajo y tapa el teclado (desde Android 11 un Toast de texto ya no se puede mover).
 * Se usa igual que un Toast: A47_Aviso.makeText(ctx, texto, Toast.LENGTH_SHORT).show().
 *
 * Se muestra en una ventanita propia de la actividad (como un diálogo), sin foco: no cierra el
 * teclado, queda por encima de los diálogos abiertos y no bloquea los toques fuera de ella.
 * Tocarla la cierra. Un aviso nuevo reemplaza al anterior. Si no hay una actividad activa, se
 * usa el Toast de siempre.
 */
public final class A47_Aviso {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<View> actual = new WeakReference<>(null);
    private static WeakReference<WindowManager> wmActual = new WeakReference<>(null);

    private final Context ctx;
    private final CharSequence texto;
    private final int duracion;

    private A47_Aviso(Context ctx, CharSequence texto, int duracion) {
        this.ctx = ctx;
        this.texto = texto;
        this.duracion = duracion;
    }

    public static A47_Aviso makeText(Context ctx, CharSequence texto, int duracion) {
        return new A47_Aviso(ctx, texto == null ? "" : texto, duracion);
    }

    public static A47_Aviso makeText(Context ctx, int resId, int duracion) {
        return new A47_Aviso(ctx, ctx == null ? "" : ctx.getText(resId), duracion);
    }

    public void show() {
        if (ctx == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) mostrar();
        else MAIN.post(this::mostrar);
    }

    private static Activity actividad(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    private void mostrar() {
        Activity act = actividad(ctx);
        if (act == null || act.isFinishing() || act.isDestroyed()
                || act.getWindow() == null || act.getWindow().getDecorView().getWindowToken() == null) {
            Toast.makeText(ctx.getApplicationContext(), texto, duracion).show();
            return;
        }
        quitarActual();
        float d = act.getResources().getDisplayMetrics().density;
        int ancho = act.getResources().getDisplayMetrics().widthPixels;

        TextView tv = new TextView(act);
        tv.setText(texto);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxWidth((int) (ancho * 0.9f));
        tv.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (10 * d));
        GradientDrawable fondo = new GradientDrawable();
        fondo.setCornerRadius(18 * d);
        fondo.setColor(Color.parseColor("#E6323232"));
        tv.setBackground(fondo);

        WindowManager wm = act.getWindowManager();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        // Sin token explícito: el WindowManager de la actividad pone el de la app, como en un
        // diálogo. (El token de la vista no sirve para TYPE_APPLICATION: daba BadTokenException
        // y todo caía al Toast de abajo — build 213.)
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = (int) (56 * d); // debajo de la barra superior, lejos del teclado
        lp.windowAnimations = android.R.style.Animation_Toast;
        try {
            wm.addView(tv, lp);
        } catch (Exception e) { // ventana no disponible: el Toast de siempre
            Toast.makeText(ctx.getApplicationContext(), texto, duracion).show();
            return;
        }
        actual = new WeakReference<>(tv);
        wmActual = new WeakReference<>(wm);
        tv.setOnClickListener(v -> quitar(wm, tv));
        // ⭐ (11-dic, Jorge) el tiempo crece con el largo del texto, para alcanzar a leerlo:
        // ~70 ms por letra; corto entre 2,5 y 6 s, largo entre 4 y 12 s. Tocarlo lo cierra antes.
        int letras = texto.length();
        long ms = duracion == Toast.LENGTH_LONG
                ? Math.max(4000, Math.min(12000, letras * 70L))
                : Math.max(2500, Math.min(6000, letras * 70L));
        MAIN.postDelayed(() -> quitar(wm, tv), ms);
    }

    private static void quitarActual() {
        View v = actual.get();
        WindowManager wm = wmActual.get();
        if (v != null && wm != null) quitar(wm, v);
    }

    private static void quitar(WindowManager wm, View v) {
        try {
            if (v.isAttachedToWindow()) wm.removeViewImmediate(v);
        } catch (Exception ignorada) { /* la actividad ya se cerró */ }
        if (actual.get() == v) actual = new WeakReference<>(null);
    }
}
