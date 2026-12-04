package com.assurance.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Getter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class RecalculTarifsBrouillonResponse {

    private Long contratId;
    private Long grilleActuelleId;
    private String grilleActuelle;
    private Long grilleCibleId;
    private String grilleCible;
    private boolean changementGrille;
    private String empreinte;
    private boolean applicable;
    private boolean recalculNecessaire;
    private int nombreGarantiesModifiees;
    @Builder.Default
    private List<String> blocages = new ArrayList<>();
    @Builder.Default
    private List<BlocageTarif> blocagesGroupes = new ArrayList<>();
    private QuittanceResponse avant;
    private QuittanceResponse apres;

    public record BlocageTarif(Long garantieId, String garantie, Long usageId, String usage,
            String message, List<String> cibles) {
    }
}
