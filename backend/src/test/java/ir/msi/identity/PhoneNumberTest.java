package ir.msi.identity;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.identity.domain.PhoneNumber;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"09123456789", "9123456789", "+989123456789", "00989123456789",
            "0912 345 6789", "۰۹۱۲۳۴۵۶۷۸۹", "٠٩١٢٣٤٥٦٧٨٩"})
    void everySpellingBecomesTheSameNumber(String input) {
        assertThat(PhoneNumber.normalize(input)).contains("+989123456789");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0912345678", "+98912345678", "02112345678", "abc09123456789", "12345"})
    void rejectsInvalidNumbers(String input) {
        assertThat(PhoneNumber.normalize(input)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+4915112345678", "004915112345678"})
    void acceptsNumbersOutsideIran(String input) {
        assertThat(PhoneNumber.normalize(input)).contains("+4915112345678");
    }
}
