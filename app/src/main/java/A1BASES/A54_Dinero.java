package A1BASES;

import android.database.Cursor;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.util.TypedValue;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ⭐ NUEVO (1-ene-2027, Jorge, BD v48): MILES CON UN DECIMAL. Única puerta entre la cifra guardada
 * y la que se ve o se escribe.
 *
 *   En la base y en los cálculos: entero en DÉCIMAS DE MIL (350,4 → 3504; precisión $100).
 *   En pantalla: formato colombiano, coma decimal y punto de miles (19.824,5). El ",0" no se escribe.
 *   Al escribir: el decimal va SOLO con coma; el punto es siempre de miles (Jorge, 1-ene-2027).
 *     "350.4" no se acepta (ni en dinero ni en unidades), y más de un decimal tampoco.
 *   En los CSV: miles con punto decimal (350.4). Un CSV viejo en miles enteros (350) se lee igual.
 *
 * Regla: ningún valor en décimas se convierte a texto ni se lee de texto fuera de esta clase.
 */
public final class A54_Dinero {

    private A54_Dinero() { }

    public static final int ESCALA = 10;

    public static final String AYUDA = "Valor no válido: coma para el decimal (uno solo) y punto para los miles, ej. 19.824,5";

    /** Motivo corto si la cifra está mal escrita, para mostrarlo en su renglón; null si está bien o vacía. */
    public static String error(String texto) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty() || "-".equals(t) || leer(t) != null) return null;
        if (t.matches("-?\\d+\\.\\d")) return "¿" + t.replace('.', ',') + "?";
        if (t.matches("-?[\\d.]*\\d[.,]\\d{2,}")) return "un solo decimal, con coma";
        return "coma decimal, punto de miles";
    }

    /** Columnas de dinero en miles hasta la BD v47 y en décimas de mil desde la v48. */
    static final Map<String, String[]> COLUMNAS = new LinkedHashMap<>();
    static {
        COLUMNAS.put("transacciones", new String[]{"c5_Valor"});
        COLUMNAS.put("historial", new String[]{"c5_Valor"});
        COLUMNAS.put("cache_registros", new String[]{"c5_Valor", "precio_unitario_inventario"});
        COLUMNAS.put("transacciones_inventario", new String[]{"precio_unitario", "costo_total"});
        COLUMNAS.put("conciliacion", new String[]{"banco_ultimo", "libros_ultimo", "diferencia_aceptada"});
        COLUMNAS.put("conciliacion_marcas", new String[]{"c5_Valor"});
        COLUMNAS.put("plantilla_item", new String[]{"valor"});
        COLUMNAS.put("plantilla_item_anterior", new String[]{"valor"});
        COLUMNAS.put("foto_renta_anual", new String[]{"saldo"});
        COLUMNAS.put("ajuste_renta", new String[]{"valor_reporte", "valor_correcto", "diferencia"});
        COLUMNAS.put("ajuste_renta_contrapartida", new String[]{"valor"});
        COLUMNAS.put("soporte_renta_concepto", new String[]{"valor_certificado"});
        COLUMNAS.put("saldo_real", new String[]{"valor"}); // BD v49 (vacía al migrar)
        COLUMNAS.put("vencimientos", new String[]{"valor_estimado"});
        COLUMNAS.put("vencimientos_facturas", new String[]{"valor"});
        // No van: foto_renta_anual.movimientos (es un conteo), conciliacion.en_curso_banco_pesos
        // (ya está en pesos) ni los textos de cache_encabezado (se leen como los escribió el usuario).
    }

    static boolean esColumna(String tabla, String columna) {
        String[] c = COLUMNAS.get(tabla);
        if (c != null) for (String x : c) if (x.equalsIgnoreCase(columna)) return true;
        return false;
    }

    // ─────────────────────────────────────────────
    //  Mostrar
    // ─────────────────────────────────────────────

    /** 198245 → "19.824,5" · 3500 → "350" · -4 → "-0,4". */
    public static String texto(long decimas) {
        String s = editable(decimas);
        int coma = s.indexOf(','), ini = s.charAt(0) == '-' ? 1 : 0;
        StringBuilder b = new StringBuilder(s);
        for (int i = (coma < 0 ? s.length() : coma) - 3; i > ini; i -= 3) b.insert(i, '.');
        return b.toString();
    }

    public static String texto(Number decimas) {
        return decimas == null ? "" : texto(decimas.longValue());
    }

    /** Para dejar en un campo que se va a corregir: sin puntos de miles ("19824,5"). */
    public static String editable(long decimas) {
        long a = Math.abs(decimas), d = a % ESCALA;
        return (decimas < 0 ? "-" : "") + a / ESCALA + (d == 0 ? "" : "," + d);
    }

    /**
     * ⭐ (1-ene-2027, Jorge) Valor de un renglón del formulario de renta: al múltiplo de mil más
     * cercano (art. 577 E.T.), con 500 hacia arriba. Se redondea el total del renglón, no cada cuenta.
     */
    static long aMil(long decimas) {
        long v = (Math.abs(decimas) + ESCALA / 2) / ESCALA * ESCALA;
        return decimas < 0 ? -v : v;
    }

    /** ⭐ (1-ene-2027, Jorge) Unidades de inventario en formato colombiano, con sus decimales: "1.234,500". */
    static String unidades(BigDecimal u) {
        String s = u.abs().toPlainString();
        int p = s.indexOf('.');
        StringBuilder entera = new StringBuilder(p < 0 ? s : s.substring(0, p));
        for (int i = entera.length() - 3; i > 0; i -= 3) entera.insert(i, '.');
        return (u.signum() < 0 ? "-" : "") + entera + (p < 0 ? "" : "," + s.substring(p + 1));
    }

    /**
     * Unidades escritas → texto con punto decimal para BigDecimal. Coma decimal y punto de miles.
     * En un artículo de 3 decimales, "40.010" sin coma es ambiguo (antes el punto era el decimal):
     * se rechaza en vez de adivinar, porque equivocarse multiplica por mil.
     */
    static String unidadesEscritas(String texto, int decimales) {
        String t = texto.trim().replace(" ", "");
        if (t.indexOf(',') >= 0) {
            String entera = t.substring(0, t.indexOf(','));
            if (entera.contains(".") && !entera.matches("-?\\d{1,3}(\\.\\d{3})+")) {
                throw new IllegalArgumentException("Unidades no válidas: coma para los decimales y punto para los miles.");
            }
            return entera.replace(".", "") + "." + t.substring(t.indexOf(',') + 1);
        }
        if (t.matches("-?\\d{1,3}(\\.\\d{3})+")) {
            if (decimales >= 3 && t.indexOf('.') == t.lastIndexOf('.')) {
                throw new IllegalArgumentException("¿" + t.replace('.', ',') + " o " + t.replace(".", "")
                        + "? Usa coma para los decimales y escribe los miles sin punto.");
            }
            return t.replace(".", "");
        }
        if (t.indexOf('.') >= 0) { // ⭐ (1-ene-2027, Jorge) "100.6": el decimal va solo con coma
            throw new IllegalArgumentException("El punto es para los miles; el decimal va con coma"
                    + (t.matches("\\d+\\.\\d+") ? ": " + t.replace('.', ',') : "."));
        }
        return t;
    }

    /** Precio por unidad (décimas por unidad) con 3 decimales: 41234.0 → "4.123,400". */
    public static String precio(double decimasPorUnidad) {
        BigDecimal v = BigDecimal.valueOf(decimasPorUnidad / ESCALA).setScale(3, RoundingMode.HALF_UP);
        String s = v.abs().toPlainString();
        int p = s.indexOf('.');
        return (v.signum() < 0 ? "-" : "") + texto(Long.parseLong(s.substring(0, p)) * ESCALA) + "," + s.substring(p + 1);
    }

    /** Reemplaza a DecimalFormat("#,##0") donde solo se muestran valores de dinero. */
    public static final class Formato {
        public String format(long decimas) { return texto(decimas); }
    }

    // ─────────────────────────────────────────────
    //  Escribir
    // ─────────────────────────────────────────────

    /** Texto digitado → décimas de mil; null si está vacío o no es una cifra válida. */
    public static Long leer(String texto) {
        if (texto == null) return null;
        String t = texto.replace("$", "").replace(" ", "").replace("\u00a0", "").trim();
        boolean negativo = t.startsWith("-");
        if (negativo || t.startsWith("+")) t = t.substring(1);
        String entera = t, decimal = "";
        int coma = t.indexOf(',');
        if (coma >= 0) {
            entera = t.substring(0, coma);
            decimal = t.substring(coma + 1);
        }
        if (entera.isEmpty() && !decimal.isEmpty()) entera = "0";
        if (!entera.matches("\\d+|\\d{1,3}(\\.\\d{3})+") || !decimal.matches("\\d?0*")) return null;
        entera = entera.replace(".", "");
        if (entera.length() > 15) return null;
        long v = Long.parseLong(entera) * ESCALA + (decimal.isEmpty() ? 0 : decimal.charAt(0) - '0');
        return negativo ? -v : v;
    }

    /** Como {@link #leer}, para donde antes iba Integer.parseInt: lanza NumberFormatException. */
    public static int entero(String texto) {
        long v = largo(texto);
        if (v > Integer.MAX_VALUE || v < -Integer.MAX_VALUE) throw new NumberFormatException("Valor demasiado grande: " + texto);
        return (int) v;
    }

    public static long largo(String texto) {
        Long v = leer(texto);
        if (v == null) throw new NumberFormatException("Valor no válido: " + texto);
        return v;
    }

    /** Teclado numérico que deja escribir coma y punto (y el signo, si se pide). */
    public static void campo(EditText e, boolean conSigno) {
        if (e == null) return;
        e.setKeyListener(DigitsKeyListener.getInstance(conSigno ? "0123456789.,-" : "0123456789.,"));
        e.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | (conSigno ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
    }

    /**
     * Igual, para dinero: si tras una pausa lo escrito no es una cifra válida ("350.4", "350,45"),
     * avisa. Sin esto, los campos que calculan en vivo (Físico) lo tomarían como vacío en silencio.
     */
    public static void campoDinero(EditText e, boolean conSigno) {
        if (e == null) return;
        campo(e, conSigno);
        Runnable revisar = () -> {
            String t = e.getText().toString();
            if (e.isAttachedToWindow() && e.hasFocus() && t.matches(".*\\d.*") && leer(t) == null) {
                A47_Aviso.makeText(e.getContext(), AYUDA, Toast.LENGTH_LONG).show();
            }
        };
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                e.removeCallbacks(revisar);
                e.postDelayed(revisar, 1500);
            }
        });
    }

    /**
     * Letra que se encoge cuando el texto pasa de 'caben' caracteres (las casillas tienen ancho
     * fijo y el decimal y los puntos las alargan): la cifra se ve completa, nunca cortada.
     */
    public static void letra(TextView v, int unidad, float base, int caben) {
        int n = v.getText().length();
        v.setTextSize(unidad, n <= caben ? base : Math.max(base * 0.5f, base * caben / n));
    }

    /** Igual, en un campo de escritura: se ajusta con cada tecla. */
    public static void letraAlEscribir(EditText e, float baseDp, int caben) {
        letra(e, TypedValue.COMPLEX_UNIT_DIP, baseDp, caben);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { letra(e, TypedValue.COMPLEX_UNIT_DIP, baseDp, caben); }
        });
    }

    /** Resultado de la calculadora (punto decimal, varios decimales) → texto del campo, a un decimal. */
    public static String deCalculadora(String resultado) {
        try {
            return editable(new BigDecimal(resultado.trim()).movePointRight(1)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact());
        } catch (Exception e) {
            return resultado;
        }
    }

    /** Pesos corrientes sin signo → décimas de mil, al $100 más cercano con la mitad hacia arriba. */
    static long dePesos(long pesos) {
        return (Math.abs(pesos) + 50) / 100;
    }

    // ─────────────────────────────────────────────
    //  CSV y exportaciones (miles, punto decimal)
    // ─────────────────────────────────────────────

    /** 3504 → "350.4" · 3500 → "350". */
    public static String csv(long decimas) {
        return editable(decimas).replace(',', '.');
    }

    public static String csv(Number decimas) {
        return decimas == null ? "" : csv(decimas.longValue());
    }

    /** "350.4" o "350" (CSV viejo, en miles) → décimas; null si no es un número. */
    public static Long deCsv(String valor) {
        try {
            return new BigDecimal(valor.trim()).movePointRight(1).setScale(0, RoundingMode.HALF_UP).longValueExact();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * ⭐ (1-ene-2027) Valor de una hoja de Google → décimas de mil; null si no es válido.
     * Google exporta la cifra según el idioma de la hoja: "350,4" en español o "350.4" en inglés.
     * Por eso aquí, y solo aquí, también vale el punto con un dígito. "19.824" son miles; lo que
     * tenga más de un decimal no se acepta.
     */
    static Long deHoja(String valor) {
        if (valor == null) return null;
        String t = valor.replace("$", "").replace(" ", "").replace("\u00a0", "").trim();
        if (t.matches("[-+]?(\\d+|\\d{1,3}(,\\d{3})+)\\.\\d")) t = t.replace(",", "").replace('.', ',');
        return leer(t);
    }

    /** Celda de una tabla de la base (v48 o posterior) para CSV: dinero en miles; lo demás, igual. */
    static String celdaCsv(Cursor c, int i, String tabla, String columna) {
        if (c.isNull(i)) return "";
        if (!esColumna(tabla, columna)) return c.getString(i);
        if (c.getType(i) == Cursor.FIELD_TYPE_FLOAT) {
            return BigDecimal.valueOf(c.getDouble(i)).movePointLeft(1).stripTrailingZeros().toPlainString();
        }
        return csv(c.getLong(i));
    }
}
