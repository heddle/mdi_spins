package edu.cnu.mdi.spins.model;

/**
 * Reads complex numbers as people write them: 1, -i, 0.5+0.5i, 1/sqrt(2),
 * exp(i pi/3). Products need no sign, and are worked out from left to right with
 * quotients, so 1/2i is half of i.
 */
public final class ComplexText {

    private final String text;
    private int at;

    private ComplexText(String text) {
        this.text = text;
    }

    /** @throws IllegalArgumentException if the text is not a finite number */
    public static Complex parse(String text) {
        ComplexText reader = new ComplexText(text.replaceAll("\\s+", " ").trim()
                .replace('\u2212', '-').replace("\u221a", "sqrt").replace("\u03c0", "pi"));
        Complex value = reader.sum();
        reader.require(reader.next() == 0);
        reader.require(Double.isFinite(value.re()) && Double.isFinite(value.im()));
        return value;
    }

    private void require(boolean condition) {
        if (!condition) {
            throw new IllegalArgumentException("Not a number: " + text);
        }
    }

    /** The next character that is not a space, or 0 at the end. */
    private char next() {
        while (at < text.length() && text.charAt(at) == ' ') {
            at++;
        }
        return at < text.length() ? text.charAt(at) : 0;
    }

    private boolean take(char c) {
        if (next() != c) {
            return false;
        }
        at++;
        return true;
    }

    private boolean take(String word) {
        next();
        if (!text.startsWith(word, at)) {
            return false;
        }
        at += word.length();
        return true;
    }

    private Complex sum() {
        boolean negative = take('-');
        if (!negative) {
            take('+');
        }
        Complex sum = product().times(negative ? -1 : 1);
        while (next() == '+' || next() == '-') {
            double sign = text.charAt(at++) == '-' ? -1 : 1;
            sum = sum.plus(product().times(sign));
        }
        return sum;
    }

    private Complex product() {
        Complex product = factor();
        while (true) {
            if (take('/')) {
                Complex divisor = factor();
                product = product.times(divisor.conjugate()).times(1 / divisor.normSquared());
            } else if (take('*') || next() != 0 && "+-)".indexOf(next()) < 0) {
                product = product.times(factor());
            } else {
                return product;
            }
        }
    }

    private Complex factor() {
        char c = next();
        if (Character.isDigit(c) || c == '.') {
            return new Complex(number(), 0);
        }
        if (take("sqrt")) {
            // Without parentheses, the root is of the next number alone.
            Complex of = factor();
            require(of.im() == 0 && of.re() >= 0);
            return new Complex(Math.sqrt(of.re()), 0);
        }
        if (take("exp")) {
            require(next() == '(');
            Complex power = factor();
            return new Complex(Math.cos(power.im()), Math.sin(power.im())).times(Math.exp(power.re()));
        }
        if (take("pi")) {
            return new Complex(Math.PI, 0);
        }
        if (take('i')) {
            return new Complex(0, 1);
        }
        require(take('('));
        Complex inside = sum();
        require(take(')'));
        return inside;
    }

    private double number() {
        int start = at;
        while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '.')) {
            at++;
        }
        try {
            return Double.parseDouble(text.substring(start, at));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a number: " + text, e);
        }
    }
}
