package com.example.calculadora;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private TextView tvDisplay;
    private final StringBuilder current = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Referencia directa al TextView de la pantalla
        tvDisplay = findViewById(R.id.tvDisplay);
        setupButtons();
        updateDisplay();
    }

    private void setupButtons() {
        int[] digitIds = new int[]{R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4, R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9};
        View.OnClickListener digitListener = v -> {
            Button b = (Button) v;
            String txt = b.getText().toString();
            if (current.length() == 1 && current.charAt(0) == '0') {
                // reemplazar cero inicial
                if (txt.equals("0")) return;
                current.setLength(0);
            }
            current.append(txt);
            updateDisplay();
        };
        for (int id : digitIds) findViewById(id).setOnClickListener(digitListener);

        findViewById(R.id.btnDot).setOnClickListener(v -> {
            // usar punto como separador decimal en lógica interna
            if (canAppendDot()) {
                current.append('.');
                updateDisplay();
            }
        });

        findViewById(R.id.btnClear).setOnClickListener(v -> {
            current.setLength(0);
            updateDisplay();
        });

        findViewById(R.id.btnDel).setOnClickListener(v -> {
            if (current.length() > 0) {
                current.setLength(current.length() - 1);
                updateDisplay();
            }
        });

        findViewById(R.id.btnAdd).setOnClickListener(opListener("+"));
        findViewById(R.id.btnSub).setOnClickListener(opListener("-"));
        findViewById(R.id.btnMul).setOnClickListener(opListener("*"));
        findViewById(R.id.btnDiv).setOnClickListener(opListener("/"));

        findViewById(R.id.btnEq).setOnClickListener(v -> {
            String expr = current.toString();
            if (expr.isEmpty()) return;
            try {
                String result = evaluateExpression(expr);
                current.setLength(0);
                current.append(result);
                updateDisplay();
            } catch (Exception e) {
                if (tvDisplay != null) tvDisplay.setText(getString(R.string.error));
                current.setLength(0);
            }
        });
    }

    private View.OnClickListener opListener(String op) {
        return v -> {
            if (current.length() == 0) {
                // permitir signo negativo al inicio
                if (op.equals("-")) {
                    current.append('-');
                    updateDisplay();
                }
                return;
            }
            char last = current.charAt(current.length() - 1);
            if (isOperator(last)) {
                // reemplazar operador
                current.setCharAt(current.length() - 1, op.charAt(0));
            } else {
                current.append(op);
            }
            updateDisplay();
        };
    }

    private boolean canAppendDot() {
        // no permitir más de un punto en el número actual
        int i = current.length() - 1;
        while (i >= 0 && !isOperator(current.charAt(i))) i--;
        String token = current.substring(i + 1);
        return !token.contains(".");
    }

    private boolean isOperator(char c) {
        return c == '+' || c == '-' || c == '*' || c == '/';
    }

    private void updateDisplay() {
        String s = current.length() == 0 ? "0" : current.toString();
        // mostrar coma en lugar de punto para UI si es necesario
        if (tvDisplay != null) tvDisplay.setText(s.replace('.', ','));
    }

    // Evaluador simple: convierte la expresión en tokens y evalúa respetando prioridad (*,/) antes que (+,-)
    private String evaluateExpression(String expr) throws Exception {
        // normalizar comas a puntos
        expr = expr.replace(',', '.');
        List<String> tokens = tokenize(expr);
        if (tokens.isEmpty()) throw new Exception("Empty");

        // Primera pasada: multiplicaciones y divisiones
        List<String> stack = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            if (t.equals("*") || t.equals("/")) {
                String left = stack.remove(stack.size() - 1);
                String right = tokens.get(++i);
                BigDecimal a = new BigDecimal(left);
                BigDecimal b = new BigDecimal(right);
                BigDecimal res;
                if (t.equals("*")) res = a.multiply(b);
                else {
                    if (b.compareTo(BigDecimal.ZERO) == 0) throw new ArithmeticException("Division by zero");
                    res = a.divide(b, 10, RoundingMode.HALF_UP).stripTrailingZeros();
                }
                stack.add(res.toPlainString());
            } else {
                stack.add(t);
            }
        }

        // Segunda pasada: suma y resta
        BigDecimal result = new BigDecimal(stack.get(0));
        for (int i = 1; i < stack.size(); i += 2) {
            String op = stack.get(i);
            BigDecimal value = new BigDecimal(stack.get(i + 1));
            if (op.equals("+")) result = result.add(value);
            else if (op.equals("-")) result = result.subtract(value);
            else throw new Exception("Unknown operator");
        }

        // Formatear resultado: usar coma en UI pero internamente usar punto
        String out = result.stripTrailingZeros().toPlainString();
        if (out.contains(".")) {
            // limitar longitud razonable
            if (out.length() > 16) out = result.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }
        return out.replace('.', ',');
    }

    private List<String> tokenize(String expr) throws Exception {
        List<String> tokens = new ArrayList<>();
        StringBuilder num = new StringBuilder();
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.') {
                num.append(c);
            } else if (isOperator(c)) {
                if (num.length() > 0) {
                    tokens.add(num.toString());
                    num.setLength(0);
                }
                // manejar signo negativo como parte del número si está al inicio o después de otro operador
                if (c == '-' && (tokens.isEmpty() || isOperator(tokens.get(tokens.size() - 1).charAt(0)))) {
                    num.append('-');
                } else {
                    tokens.add(String.valueOf(c));
                }
            } else {
                throw new Exception("Invalid char: " + c);
            }
        }
        if (num.length() > 0) tokens.add(num.toString());
        return tokens;
    }
}