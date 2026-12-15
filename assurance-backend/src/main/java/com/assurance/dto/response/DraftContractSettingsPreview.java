package com.assurance.dto.response;

import java.util.List;

public record DraftContractSettingsPreview(
        String empreinte,
        boolean confirmationRequise,
        List<Modification> modifications,
        QuittanceResponse avant,
        QuittanceResponse apres,
        List<String> vehicules,
        List<String> remorques,
        boolean primesManuelles,
        boolean assistanceInchangee
) {
    public record Modification(String champ, String avant, String apres) {}
}
