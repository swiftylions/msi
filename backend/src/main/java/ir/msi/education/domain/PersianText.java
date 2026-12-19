package ir.msi.education.domain;

/** Arabic and Persian keyboards type different yeh and kaf; store and search one form. */
public final class PersianText {

    private PersianText() {
    }

    public static String normalize(String text) {
        return text.replace('\u064A', '\u06CC').replace('\u0643', '\u06A9');
    }
}
