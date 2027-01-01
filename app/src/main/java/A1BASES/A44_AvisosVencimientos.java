package A1BASES;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.Calendar;
import java.util.List;

/**
 * ⭐ NUEVO (4-dic, Jorge, proyecto vencimientos → registro contable, fase 1)
 * Notificación del teléfono a la hora que escoja el usuario (7:00 a.m. por defecto) con los vencimientos del día: el día del aviso previo
 * (paso previo, p. ej. trasladar del bolsillo) y el día del vencimiento.
 *  - La alarma se programa al abrir la app (C2_ActivityMenu), al reiniciar el teléfono y al
 *    actualizar la app; cada aviso programa el del día siguiente.
 *  - Alarma no exacta (setAndAllowWhileIdle): no pide el permiso de alarmas exactas; con el
 *    teléfono en reposo puede llegar unos minutos después de las 7:00.
 *  - Lee la base con un ayudante propio que se cierra al terminar, para no dejar la base abierta
 *    si después se aplica una restauración pendiente.
 */
public class A44_AvisosVencimientos extends BroadcastReceiver {

    static final String ACCION = "com.jj.appbalancev31.AVISO_VENCIMIENTOS";
    private static final String CANAL = "vencimientos";
    private static final int ID_NOTIFICACION = 4401;
    public static final int HORA = 7;          // hora por defecto (Jorge, 4-dic)
    private static final String PREFS = "avisos_vencimientos";

    /** ⭐ (4-dic, Jorge) Hora del aviso configurable por el usuario: {hora, minuto}. */
    public static int[] hora(Context ctx) {
        android.content.SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new int[]{p.getInt("hora", HORA), p.getInt("minuto", 0)};
    }

    /** Guarda la hora del aviso y reprograma la alarma. */
    public static void guardarHora(Context ctx, int hora, int minuto) {
        // ⭐ (4-dic) el primer aviso tras cambiar la hora sale aunque ese día no haya nada, para
        // comprobar que la alarma programada sí llega
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("hora", hora).putInt("minuto", minuto).putBoolean("mostrar_vacio", true).apply();
        programar(ctx);
    }

    /** ⭐ (4-dic) Diagnóstico para el menú 🔔: próxima alarma, si es exacta y último disparo. */
    public static String diagnostico(Context ctx) {
        android.content.SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d/M h:mm a", new java.util.Locale("es", "CO"));
        long prog = p.getLong("programado", 0), ult = p.getLong("ultimo_disparo", 0);
        boolean permiso = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx.getApplicationContext(),
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        return "Próximo aviso: " + (prog == 0 ? "sin programar" : f.format(new java.util.Date(prog)))
                + (p.getBoolean("exacta", false) ? " (exacta)" : " (no exacta)")
                + "\nÚltima vez que llegó la alarma: " + (ult == 0 ? "nunca" : f.format(new java.util.Date(ult)))
                + "\nPermiso de notificaciones: " + (permiso ? "sí" : "NO");
    }

    public static String horaTexto(Context ctx) {
        int[] h = hora(ctx);
        return String.format(java.util.Locale.ROOT, "%d:%02d %s", h[0] % 12 == 0 ? 12 : h[0] % 12, h[1], h[0] < 12 ? "a. m." : "p. m.");
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent == null ? null : intent.getAction();
        android.content.SharedPreferences p = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (ACCION.equals(a)) {
            // ⭐ (4-dic) diagnóstico: cuándo llegó la alarma de verdad
            p.edit().putLong("ultimo_disparo", System.currentTimeMillis()).apply();
            try {
                boolean vacio = p.getBoolean("mostrar_vacio", false);
                notificar(ctx, vacio);
                if (vacio) p.edit().putBoolean("mostrar_vacio", false).apply();
            } catch (Exception ignorada) {
                // nunca debe tumbar la app; mañana vuelve a intentar
            }
        }
        programar(ctx); // también BOOT_COMPLETED y MY_PACKAGE_REPLACED
    }

    /** Programa (o reprograma) el próximo aviso a la hora configurada (7:00 a.m. por defecto). Idempotente. */
    public static void programar(Context ctx) {
        if (A53_Entorno.ES_PRUEBA) return; // ⭐ (1-ene-2027) los avisos los da solo la app real
        try {
            Context app = ctx.getApplicationContext();
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Calendar c = Calendar.getInstance();
            int[] h = hora(app);
            c.set(Calendar.HOUR_OF_DAY, h[0]);
            c.set(Calendar.MINUTE, h[1]);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1);
            Intent i = new Intent(app, A44_AvisosVencimientos.class).setAction(ACCION);
            PendingIntent pi = PendingIntent.getBroadcast(app, 0, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            // ⭐ (4-dic, build 183) Alarma EXACTA cuando el sistema la permite (USE_EXACT_ALARM en
            // Android 13+; en 12 depende de "Alarmas y recordatorios"). La no exacta del build 182
            // podía llegar muy tarde o no llegar con el equipo en reposo.
            boolean exacta = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            if (exacta) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            }
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putLong("programado", c.getTimeInMillis()).putBoolean("exacta", exacta).apply();
        } catch (Exception ignorada) {
            // sin alarma no se rompe nada: el indicador ⏰ de F1 sigue funcionando
        }
    }

    /**
     * Muestra la notificación del día.
     * @param prueba true desde "🔔 Probar aviso": la muestra aunque hoy no haya nada.
     * @return false si falta el permiso de notificaciones.
     */
    public static boolean notificar(Context ctx, boolean prueba) {
        Context app = ctx.getApplicationContext();
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        List<String> lineas;
        A1_1_AyudanteBD ay = new A1_1_AyudanteBD(app, A1_1_AyudanteBD.balanceSqlite_String_PSF,
                null, A1_1_AyudanteBD.version1BalanceSqlite_int_PSF);
        try {
            lineas = A42_Vencimientos.lineasAviso(ay.getReadableDatabase(), A42_Vencimientos.hoy());
        } finally {
            ay.close();
        }
        if (lineas.isEmpty()) {
            if (!prueba) return true;
            lineas.add("Hoy no hay vencimientos ni pasos previos (prueba).");
        }

        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CANAL) == null) {
            NotificationChannel canal = new NotificationChannel(CANAL, "Vencimientos",
                    NotificationManager.IMPORTANCE_HIGH);
            canal.setDescription("Aviso de las 7:00 a.m.: pasos previos y vencimientos del día");
            nm.createNotificationChannel(canal);
        }
        Intent abrir = app.getPackageManager().getLaunchIntentForPackage(app.getPackageName());
        PendingIntent alTocar = abrir == null ? null : PendingIntent.getActivity(app, 0, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.InboxStyle estilo = new NotificationCompat.InboxStyle();
        for (String l : lineas) estilo.addLine(l);
        String titulo = "⏰ Vencimientos de hoy" + (lineas.size() > 1 ? " (" + lineas.size() + ")" : "");
        NotificationCompat.Builder b = new NotificationCompat.Builder(app, CANAL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(titulo)
                .setContentText(lineas.get(0))
                .setStyle(estilo)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);
        if (alTocar != null) b.setContentIntent(alTocar);
        try {
            NotificationManagerCompat.from(app).notify(ID_NOTIFICACION, b.build());
        } catch (SecurityException e) {
            return false;
        }
        return true;
    }
}
