package A1BASES;

import android.content.Context;
import android.os.Environment;
import android.util.Log;
import android.widget.Toast;

import java.io.File;

import A2QueryBD.A22_QueryManager;

/**
 * Clase mejorada para gestionar la subida de archivos CSV a Google Drive
 * con sistema de rotación automática de backups (máximo 5 por tipo)
 */
public class A6_3_CSVDriveUploader {

    private static final String TAG = "CSVDriveUploader";
    private static final String CARPETA_BALANCE = "/" + A53_Entorno.CARPETA + "/";

    // Instancias
    A5_1_BackupManager a6_backupManager;

    /**
     * Guarda transacciones localmente y las sube a Drive con rotación automática
     * Mantiene solo los últimos 5 backups del mismo tipo
     *
     * @param context Contexto de la aplicación
     * @param nombreArchivo Nombre base del archivo (se agregará timestamp automáticamente)
     * @param folderId ID de la carpeta en Google Drive
     */
    // ⭐ CAMBIO E0 (17-nov, Jorge): devuelve true si el respaldo LOCAL quedó escrito y verificado
    // (la subida a Drive sigue en segundo plano). Quien vaya a borrar datos debe revisar este valor.
    public static boolean guardarYSubirTransacciones(Context context, String nombreArchivo, String folderId, int maxBackups) {
        Log.d("CSVDriveUploader", "═══════════════════════════════════════");
        Log.d("CSVDriveUploader", "INICIO guardarYSubirTransacciones");
        Log.d("CSVDriveUploader", "Archivo: " + nombreArchivo);
        Log.d("CSVDriveUploader", "FolderId: " + folderId);
        Log.d("CSVDriveUploader", "MaxBackups: " + maxBackups);  // ← CORREGIDO: era maxArchivos
        Log.d("CSVDriveUploader", "═══════════════════════════════════════");

        boolean guardadoOk = false;
        try {
            // 1. Guardar archivo localmente
            guardadoOk = A5_1_BackupManager.guardarTodasLasTransancionsAUnArchivoCSV(context, nombreArchivo);
            if (!guardadoOk) {
                Log.e("CSVDriveUploader", "✗ Respaldo local falló: " + nombreArchivo);
                return false;
            }
            Log.d("CSVDriveUploader", "✓ Archivo guardado localmente: " + nombreArchivo);

            // 2. Verificar que existe
            String filePath = Environment.getExternalStorageDirectory().getPath() + CARPETA_BALANCE;
            String filePathAndfileName = filePath + nombreArchivo;
            File archivo = new File(filePathAndfileName);

            if (archivo.exists()) {
                Log.d("CSVDriveUploader", "✓ Archivo verificado, tamaño: " + archivo.length() + " bytes");
                Log.d("CSVDriveUploader", "→ Iniciando subida a Drive...");

                // 3. Subir a Drive con rotación
                A6_1_GoogleDriveManager driveManager = new A6_1_GoogleDriveManager(
                        context, filePath, nombreArchivo, folderId, maxBackups  // ← CORREGIDO
                );
                driveManager.uploadFileToDrive();
                Log.d("CSVDriveUploader", "✓ Proceso de subida iniciado para: " + nombreArchivo);
            } else {
                String mensaje = "✗ El archivo no existe: " + nombreArchivo;
                Log.e("CSVDriveUploader", mensaje);
                A1BASES.A47_Aviso.makeText(context, mensaje, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e("CSVDriveUploader", "✗✗✗ ERROR en guardarYSubirTransacciones: " + e.getMessage(), e);
            A1BASES.A47_Aviso.makeText(context, "Error al procesar backup: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }

        Log.d("CSVDriveUploader", "═══════════════════════════════════════");
        Log.d("CSVDriveUploader", "FIN guardarYSubirTransacciones");
        Log.d("CSVDriveUploader", "═══════════════════════════════════════");
        return guardadoOk;
    }

    /**
     * Guarda cuentas localmente y las sube a Drive con rotación automática
     * Mantiene solo los últimos 5 backups del mismo tipo
     *
     * @param context Contexto de la aplicación
     * @param nombreArchivo Nombre base del archivo (se agregará timestamp automáticamente)
     * @param folderId ID de la carpeta en Google Drive
     */
    public static void guardarYSubirCuentas(Context context, String nombreArchivo, String folderId) {
        try {
            // 1. Inicializar managers
            A5_1_BackupManager a6_backupManager = new A5_1_BackupManager();
            A22_QueryManager a22QueryManager = new A22_QueryManager(context);

            // 2. Guardar archivo localmente
            a6_backupManager.backupCuentasArchivoCSV(nombreArchivo, a22QueryManager);
            Log.d(TAG, "Archivo de cuentas guardado localmente: " + nombreArchivo);

            // 3. Verificar que el archivo existe
            String filePath = Environment.getExternalStorageDirectory().getPath() + CARPETA_BALANCE;
            String filePathAndfileName = filePath + nombreArchivo;
            File archivo = new File(filePathAndfileName);

            if (archivo.exists()) {
                // 4. Subir a Drive (incluye rotación automática)
                A6_1_GoogleDriveManager driveManager = new A6_1_GoogleDriveManager(
                        context,
                        filePath,
                        nombreArchivo,
                        folderId
                );
                driveManager.uploadFileToDrive();

                Log.d(TAG, "Proceso de subida iniciado para cuentas: " + nombreArchivo);

                subirRentaYPlantillas(context, folderId);
            } else {
                String mensaje = "El archivo no existe: " + nombreArchivo;
                Log.e(TAG, mensaje);
                A1BASES.A47_Aviso.makeText(context, mensaje, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error en guardarYSubirCuentas: " + e.getMessage(), e);
            A1BASES.A47_Aviso.makeText(context, "Error al procesar backup de cuentas: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // ⭐ NUEVO (21-nov, Jorge, paso 3 respaldos): extraído de guardarYSubirCuentas. Al retirar
    // el CSV de cuentas 211, F2 sigue llamando esto en cada cambio de cuentas.
    //  - (3-nov, BD v24, renta R1) el catálogo de renglones de renta (213) a Drive;
    //  - (15-nov, plantillas P3) las plantillas.
    public static void subirRentaYPlantillas(Context context, String folderId) {
        try {
            String filePath = Environment.getExternalStorageDirectory().getPath() + CARPETA_BALANCE;
            String nombreRenglones = A9_2_BackupFile.CSV_RENGLONES_RENTA.getFileName();
            if (A5_1_BackupManager.backupRenglonesRentaCSV(context, nombreRenglones)) {
                new A6_1_GoogleDriveManager(context, filePath, nombreRenglones, folderId)
                        .uploadFileToDrive();
                Log.d(TAG, "Proceso de subida iniciado para renglones de renta: " + nombreRenglones);
            }
            A27_Plantillas.respaldar(context);
        } catch (Exception e) {
            Log.e(TAG, "Error en subirRentaYPlantillas: " + e.getMessage(), e);
        }
    }

    /**
     * ⭐ NUEVO (27-sep) — Sube a Drive un CSV de cuentas que YA EXISTE en la carpeta local,
     * SIN regenerarlo desde el estado actual de la app. Pensado para "2.1 Sincronizar Cuentas
     * con Sheets" (F2_Cuentas): ese flujo primero descarga el CSV real desde Google Sheets a
     * este mismo nombre de archivo, y hasta ahora llamaba a guardarYSubirCuentas() — que
     * INMEDIATAMENTE sobrescribía ese archivo recién descargado con un export nuevo generado
     * desde la base de datos local, antes de subirlo. Eso hacía que lo subido a Drive (y lo que
     * "2.2 Importar de Sheets" termina leyendo) nunca fuera realmente el contenido de Sheets.
     * Este método hace solo el paso 2 de guardarYSubirCuentas (verificar + subir), dejando el
     * archivo tal cual quedó. No se toca guardarYSubirCuentas ni su otro uso (subirCsvBackupCrud,
     * que si necesita generar el CSV desde la BD antes de subir).
     */
    public static void subirArchivoCuentasExistenteADrive(Context context, String nombreArchivo, String folderId) {
        try {
            String filePath = Environment.getExternalStorageDirectory().getPath() + CARPETA_BALANCE;
            String filePathAndfileName = filePath + nombreArchivo;
            File archivo = new File(filePathAndfileName);

            if (archivo.exists()) {
                A6_1_GoogleDriveManager driveManager = new A6_1_GoogleDriveManager(
                        context,
                        filePath,
                        nombreArchivo,
                        folderId
                );
                driveManager.uploadFileToDrive();

                Log.d(TAG, "Proceso de subida iniciado para cuentas (archivo existente, sin regenerar): " + nombreArchivo);
            } else {
                String mensaje = "El archivo no existe: " + nombreArchivo;
                Log.e(TAG, mensaje);
                A1BASES.A47_Aviso.makeText(context, mensaje, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error en subirArchivoCuentasExistenteADrive: " + e.getMessage(), e);
            A1BASES.A47_Aviso.makeText(context, "Error al subir backup de cuentas: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}