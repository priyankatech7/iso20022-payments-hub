package com.priyankatech.payments.validation;

import java.util.Locale;
import java.util.regex.Pattern;

/** BIC / SWIFT code format check (ISO 9362): 4 bank + 2 country + 2 location + optional 3 branch. */
public final class Bic {

    private static final Pattern FORMAT = Pattern.compile("[A-Z]{4}[A-Z]{2}[A-Z0-9]{2}([A-Z0-9]{3})?");

    private Bic() {
    }

    public static boolean isValid(String bic) {
        return bic != null && FORMAT.matcher(bic.toUpperCase(Locale.ROOT)).matches();
    }
}
