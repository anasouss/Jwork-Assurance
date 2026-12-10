package com.assurance.service;

import com.assurance.entity.Contrat;
import com.assurance.entity.ContratGarantie;
import com.assurance.entity.GrilleTarifaire;
import com.assurance.entity.LigneGrilleTarifaire;
import com.assurance.entity.Remorque;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContratServiceTariffGridSelectionTest {

    @Test
    void firstSelectionDoesNotRequireRepricing() {
        Contrat draft = new Contrat();
        draft.getVehicules().add(Vehicule.builder().usage(new Usage()).build());

        assertThat(ContratService.requiresDraftTariffGridPreview(draft)).isFalse();
    }

    @Test
    void ignoresLegacyEmptyTargetsAndUnpricedDefaultGuarantees() {
        Contrat draft = new Contrat();
        draft.setGrilleTarifaire(new GrilleTarifaire());
        draft.getVehicules().add(Vehicule.builder().immatriculation(" ").build());
        draft.getRemorques().add(new Remorque());
        draft.getGaranties().add(new ContratGarantie());

        assertThat(ContratService.requiresDraftTariffGridPreview(draft)).isFalse();
    }

    @Test
    void requiresPreviewOnceAGridAndFleetPricingDataExist() {
        Contrat draft = new Contrat();
        draft.setGrilleTarifaire(new GrilleTarifaire());
        draft.getRemorques().add(Remorque.builder().immatriculation("R123").build());
        assertThat(ContratService.requiresDraftTariffGridPreview(draft)).isTrue();

        draft.getRemorques().clear();
        draft.getGaranties().add(ContratGarantie.builder().ligneGrilleTarifaire(new LigneGrilleTarifaire()).build());
        assertThat(ContratService.requiresDraftTariffGridPreview(draft)).isTrue();
    }
}
