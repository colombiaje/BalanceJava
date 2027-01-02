package A1BASES;

import android.os.Environment;

import com.jj.appbalancev31.BuildConfig;

import java.io.File;

/**
 * ⭐ NUEVO (1-ene-2027, Jorge): app real o "Balance prueba" (gradle.properties › appPrueba).
 *
 * "Balance prueba" se instala al lado de la real. Android ya le da base y preferencias propias;
 * lo que las dos apps compartirían es la carpeta "Balance" del almacenamiento y las carpetas de
 * Drive, cuya rotación borra copias. Por eso la prueba:
 *   - escribe solo en la carpeta "Balance prueba";
 *   - no usa Drive (ni respaldos ni Sheets);
 *   - firma sus respaldos con el prefijo PRUEBA;
 *   - lee los respaldos de la app real para restaurarlos, sin modificarlos.
 */
public final class A53_Entorno {

    private A53_Entorno() { }

    public static final boolean ES_PRUEBA = BuildConfig.ES_PRUEBA;

    /** Carpeta de la app real (la prueba solo la lee, para restaurar). */
    public static final String CARPETA_REAL = "Balance";

    /** Carpeta de trabajo de esta app en el almacenamiento compartido. */
    public static final String CARPETA = ES_PRUEBA ? "Balance prueba" : CARPETA_REAL;

    public static final String AUTORIDAD_ARCHIVOS = BuildConfig.APPLICATION_ID + ".fileprovider";

    public static final String EQUIPO_PRUEBA = "PRUEBA";

    public static final String SIN_DRIVE = "Balance prueba no usa Drive (a propósito, para no tocar los respaldos reales)";

    /** Carpetas ajenas donde la prueba busca respaldos .db para restaurar (solo lectura). */
    static File[] carpetasSoloLectura() {
        if (!ES_PRUEBA) return new File[0];
        return new File[]{
                new File(Environment.getExternalStorageDirectory(), CARPETA_REAL + "/Respaldos completos"),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)};
    }
}
