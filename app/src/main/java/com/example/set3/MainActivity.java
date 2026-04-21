package com.example.set3;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private TextView displayText;
    private TextView expressionText;
    private Button   btnMode;

    // Part 1 — SEQ mode state
    private final StringBuilder currentInput = new StringBuilder();
    private double  previousResult  = 0.0;
    private String  currentOperator = null;
    private boolean hasPrevious     = false;
    private boolean lastWasEquals   = false;
    private boolean errorState      = false;

    // Part 3 — EXP mode state
    private boolean expressionMode = false; // false = SEQ, true = EXP
    private final List<String> exprTokens = new ArrayList<>();

    // Part 2.3 — History
    static final List<String> history = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        displayText    = findViewById(R.id.displayText);
        expressionText = findViewById(R.id.expressionText);
        btnMode        = findViewById(R.id.btnMode);

        // Digit buttons — text is used as the digit value
        int[] digitIds = {
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        };
        for (int id : digitIds) {
            Button btn = findViewById(id);
            btn.setOnClickListener(v -> onDigitPressed(btn.getText().toString()));
        }

        // Operator buttons — hardcoded operator strings, not button text
        findViewById(R.id.btnAdd).setOnClickListener(v -> onOperatorPressed("+"));
        findViewById(R.id.btnSub).setOnClickListener(v -> onOperatorPressed("-"));
        findViewById(R.id.btnMul).setOnClickListener(v -> onOperatorPressed("*"));
        findViewById(R.id.btnDiv).setOnClickListener(v -> onOperatorPressed("/"));
        findViewById(R.id.btnPow).setOnClickListener(v -> onOperatorPressed("^"));

        findViewById(R.id.btnEq).setOnClickListener(v    -> onEqualsPressed());
        findViewById(R.id.btnClear).setOnClickListener(v -> onClearPressed());

        // Part 2.2 — Base conversion
        findViewById(R.id.btnBin).setOnClickListener(v  -> onBaseConversion(2));
        findViewById(R.id.btnOct).setOnClickListener(v  -> onBaseConversion(8));
        findViewById(R.id.btnHex).setOnClickListener(v  -> onBaseConversion(16));

        // Part 2.3 — History screen
        findViewById(R.id.btnHist).setOnClickListener(v ->
            startActivity(new Intent(this, HistoryActivity.class)));

        findViewById(R.id.btnBackspace).setOnClickListener(v -> onBackspacePressed());

        // Part 3 — Mode toggle
        btnMode.setOnClickListener(v -> toggleMode());
    }

    private void onDigitPressed(String digit) {
        if (errorState) return;

        if (expressionMode) {
            // After = in EXP mode: start a fresh expression
            if (lastWasEquals) {
                resetState();
            }
            stripLeadingZero();
            currentInput.append(digit);
            refreshExpressionLine();
            updateDisplay(currentInput.toString());

        } else {
            // SEQ mode (Part 1)
            if (lastWasEquals) resetState();
            stripLeadingZero();
            currentInput.append(digit);
            updateDisplay(currentInput.toString());
        }
    }

    private void onOperatorPressed(String operator) {
        if (errorState) return;

        if (expressionMode) {
            // After =: continue from the previous result
            if (lastWasEquals && currentInput.length() == 0 && exprTokens.isEmpty()) {
                exprTokens.add(formatNumber(previousResult));
                lastWasEquals = false;
            }

            if (currentInput.length() > 0) {
                exprTokens.add(currentInput.toString());
                currentInput.setLength(0);
            } else if (exprTokens.isEmpty()) {
                return;
            }

            // Replace a trailing operator instead of stacking two operators
            if (!exprTokens.isEmpty() && isOperator(exprTokens.get(exprTokens.size() - 1))) {
                exprTokens.set(exprTokens.size() - 1, operator);
            } else {
                exprTokens.add(operator);
            }

            refreshExpressionLine();
            updateDisplay(getLastNumber());

        } else {
            // SEQ mode (Part 1) — evaluate immediately, left-to-right
            if (currentInput.length() > 0) {
                double inputVal = parseInput();
                if (hasPrevious && currentOperator != null) {
                    Double result = compute(previousResult, inputVal, currentOperator);
                    if (result == null) return;
                    previousResult = result;
                } else {
                    previousResult = inputVal;
                    hasPrevious    = true;
                }
                updateDisplay(formatNumber(previousResult));
                currentInput.setLength(0);
            } else {
                if (!hasPrevious) return;
            }
            currentOperator = operator;
            lastWasEquals   = false;
            expressionText.setText(formatNumber(previousResult) + " " + operator);
            expressionText.setVisibility(View.VISIBLE);
        }
    }

    private void onEqualsPressed() {
        if (errorState) return;

        if (expressionMode) {
            if (currentInput.length() > 0) {
                exprTokens.add(currentInput.toString());
                currentInput.setLength(0);
            }
            if (exprTokens.isEmpty()) return;

            while (!exprTokens.isEmpty() && isOperator(exprTokens.get(exprTokens.size() - 1))) {
                exprTokens.remove(exprTokens.size() - 1);
            }
            if (exprTokens.isEmpty()) return;

            String exprStr = String.join(" ", exprTokens);

            List<String> rpn    = toRPN(exprTokens);
            double       result = evalRPN(rpn);

            if (Double.isNaN(result)) { showError(); return; }

            previousResult = result;
            history.add(exprStr + " = " + formatNumber(result));

            expressionText.setVisibility(View.GONE);
            exprTokens.clear();
            updateDisplay(formatNumber(result));
            lastWasEquals = true;

        } else {
            // SEQ mode (Part 1)
            if (currentOperator == null || currentInput.length() == 0) return;

            double inputVal  = parseInput();
            String leftStr   = formatNumber(previousResult);
            Double result    = compute(previousResult, inputVal, currentOperator);
            if (result == null) return;

            history.add(leftStr + " " + currentOperator + " "
                        + formatNumber(inputVal) + " = " + formatNumber(result));

            previousResult = result;
            updateDisplay(formatNumber(previousResult));
            currentInput.setLength(0);
            lastWasEquals = true;
            expressionText.setVisibility(View.GONE);
        }
    }

    private void onBackspacePressed() {
        if (errorState) return;
        if (currentInput.length() > 0) {
            currentInput.deleteCharAt(currentInput.length() - 1);
            String display = currentInput.length() > 0 ? currentInput.toString() : "0";
            updateDisplay(display);
            if (expressionMode) refreshExpressionLine();
        }
    }

    private void onClearPressed() {
        resetState();
        expressionText.setVisibility(View.GONE);
        expressionText.setText("");
        updateDisplay("0");
    }

    private void onBaseConversion(int base) {
        if (errorState) return;

        double val = hasPrevious ? previousResult : parseInput();

        if (val != Math.rint(val) || Double.isInfinite(val)) {
            showError();
            return;
        }
        long lv = (long) val;

        String converted;
        switch (base) {
            case 2:  converted = "0b" + Long.toBinaryString(lv);              break;
            case 8:  converted = "0o" + Long.toOctalString(lv);               break;
            case 16: converted = "0x" + Long.toHexString(lv).toUpperCase();   break;
            default: converted = String.valueOf(lv);
        }
        updateDisplay(converted);
    }

    private void toggleMode() {
        expressionMode = !expressionMode;
        btnMode.setText(expressionMode ? "EXP" : "SEQ");
        resetState();
        expressionText.setVisibility(View.GONE);
        expressionText.setText("");
        updateDisplay("0");
    }

    private List<String> toRPN(List<String> tokens) {
        List<String>   output  = new ArrayList<>();
        Deque<String>  opStack = new ArrayDeque<>();

        for (String token : tokens) {
            if (isOperator(token)) {
                while (!opStack.isEmpty() && isOperator(opStack.peek())) {
                    String top = opStack.peek();
                    // Pop if higher precedence or same precedence and left-associative
                    if (precedence(top) > precedence(token) ||
                        (precedence(top) == precedence(token) && !isRightAssoc(token))) {
                        output.add(opStack.pop());
                    } else {
                        break;
                    }
                }
                opStack.push(token);
            } else {
                output.add(token);
            }
        }
        while (!opStack.isEmpty()) {
            output.add(opStack.pop());
        }
        return output;
    }

    private double evalRPN(List<String> rpn) {
        Deque<Double> stack = new ArrayDeque<>();
        for (String token : rpn) {
            if (isOperator(token)) {
                if (stack.size() < 2) return Double.NaN;
                double b = stack.pop();
                double a = stack.pop();
                Double r = compute(a, b, token);
                if (r == null) return Double.NaN;
                stack.push(r);
            } else {
                try {
                    stack.push(Double.parseDouble(token));
                } catch (NumberFormatException e) {
                    return Double.NaN;
                }
            }
        }
        return stack.isEmpty() ? Double.NaN : stack.pop();
    }

    private boolean isOperator(String s) {
        return "+".equals(s) || "-".equals(s) || "*".equals(s)
                || "/".equals(s) || "^".equals(s);
    }

    private int precedence(String op) {
        switch (op) {
            case "+": case "-": return 1;
            case "*": case "/": return 2;
            case "^":           return 3;
            default:            return 0;
        }
    }

    private boolean isRightAssoc(String op) {
        return "^".equals(op);
    }
    private Double compute(double left, double right, String op) {
        switch (op) {
            case "+": return left + right;
            case "-": return left - right;
            case "*": return left * right;
            case "/":
                if (right == 0.0) { showError(); return null; }
                return left / right;
            case "^": return Math.pow(left, right);
            default:  return left;
        }
    }

    private void showError() {
        errorState      = true;
        currentOperator = null;
        hasPrevious     = false;
        currentInput.setLength(0);
        exprTokens.clear();
        updateDisplay("Error");
    }

    private void resetState() {
        currentInput.setLength(0);
        previousResult  = 0.0;
        currentOperator = null;
        hasPrevious     = false;
        lastWasEquals   = false;
        errorState      = false;
        exprTokens.clear();
    }

    private void updateDisplay(String text) {
        displayText.setText(text);
    }
    private void refreshExpressionLine() {
        if (!expressionMode) return;
        if (exprTokens.isEmpty()) {
            expressionText.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String t : exprTokens) sb.append(t).append(" ");
        expressionText.setText(sb.toString().trim());
        expressionText.setVisibility(View.VISIBLE);
    }

    private String getLastNumber() {
        for (int i = exprTokens.size() - 1; i >= 0; i--) {
            if (!isOperator(exprTokens.get(i))) return exprTokens.get(i);
        }
        return "0";
    }

    private void stripLeadingZero() {
        if (currentInput.length() == 1 && currentInput.charAt(0) == '0') {
            currentInput.setLength(0);
        }
    }

    private double parseInput() {
        if (currentInput.length() == 0) return 0.0;
        try {
            return Double.parseDouble(currentInput.toString());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private String formatNumber(double value) {
        if (!Double.isInfinite(value) && value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }
}
