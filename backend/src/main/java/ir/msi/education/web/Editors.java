package ir.msi.education.web;

import ir.msi.education.application.Editor;
import ir.msi.identity.AccountPrincipal;

final class Editors {

    private Editors() {
    }

    /** ADMIN and OWNER are staff; the roles are fixed on the account, never taken from the request. */
    static Editor of(AccountPrincipal me) {
        boolean staff = me.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_OWNER"));
        return new Editor(me.accountId(), staff);
    }
}
