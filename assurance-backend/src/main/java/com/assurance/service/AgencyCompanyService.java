package com.assurance.service;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.CompanyCatalogueActivity;
import com.assurance.dto.request.UpsertAgenceRequest.CompanyAssignment;
import com.assurance.entity.Agence;
import com.assurance.entity.AgenceCompagnieAssistance;
import com.assurance.entity.AgenceCompagnieAssurance;
import com.assurance.exception.BadRequestException;
import com.assurance.repository.AgenceCompagnieAssistanceRepository;
import com.assurance.repository.AgenceCompagnieAssuranceRepository;
import com.assurance.repository.CompagnieAssistanceRepository;
import com.assurance.repository.CompagnieAssuranceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgencyCompanyService {
    private final CatalogueActivityService activity;
    private final CompagnieAssuranceRepository insurers;
    private final CompagnieAssistanceRepository providers;
    private final AgenceCompagnieAssuranceRepository insuranceLinks;
    private final AgenceCompagnieAssistanceRepository assistanceLinks;

    public record Option(boolean assistance, Long compagnieId, String nom, boolean disponible,
                         boolean actif, String codeIntermediaire) {
    }

    @Transactional(readOnly = true)
    public List<Option> options(Long agencyId) {
        Map<Long, AgenceCompagnieAssurance> insurance = agencyId == null ? Map.of() :
                insuranceLinks.findByAgenceId(agencyId).stream().collect(Collectors.toMap(
                        link -> link.getCompagnieAssurance().getId(), link -> link));
        Map<Long, AgenceCompagnieAssistance> assistance = agencyId == null ? Map.of() :
                assistanceLinks.findByAgenceId(agencyId).stream().collect(Collectors.toMap(
                        link -> link.getCompagnieAssistance().getId(), link -> link));
        List<Option> result = new ArrayList<>();
        insurers.findAll(Sort.by("nom")).forEach(company -> {
            var link = insurance.get(company.getId());
            result.add(new Option(false, company.getId(), company.getNom(), company.getActif(),
                    link != null && Boolean.TRUE.equals(link.getActif()), link == null ? null : link.getCodeIntermediaire()));
        });
        providers.findAll(Sort.by("nom")).forEach(company -> {
            var link = assistance.get(company.getId());
            result.add(new Option(true, company.getId(), company.getNom(), company.getActif(),
                    link != null && Boolean.TRUE.equals(link.getActif()), link == null ? null : link.getCodeIntermediaire()));
        });
        return result;
    }

    // Only apply explicit changes. A profile-only save cannot remove company access.
    @Transactional
    public void apply(Agence agency, List<CompanyAssignment> changes) {
        var seen = new HashSet<String>();
        for (var change : changes) {
            Long id = change.compagnieId();
            if (!seen.add(change.assistance() + ":" + id)) {
                throw new BadRequestException("Compagnie sélectionnée plusieurs fois.");
            }
            String code = change.codeIntermediaire() == null ? null : change.codeIntermediaire().trim();
            if (code != null && code.isEmpty()) code = null;
            if (change.assistance()) {
                var company = providers.findById(id)
                        .orElseThrow(() -> new BadRequestException("Compagnie inconnue."));
                var existing = assistanceLinks.findByAgenceIdAndCompagnieAssistanceId(agency.getId(), id);
                if (existing.isEmpty() && !change.actif()) continue;
                if (change.actif() && !Boolean.TRUE.equals(company.getActif())) {
                    throw new BadRequestException("Compagnie inactive : " + company.getNom());
                }
                var link = existing.orElseGet(() -> AgenceCompagnieAssistance.builder()
                        .agence(agency).compagnieAssistance(company).build());
                var before = existing.map(CompanyCatalogueActivity::state).orElse(null);
                link.setActif(change.actif());
                if (change.actif()) link.setCodeIntermediaire(code);
                assistanceLinks.save(link);
                activity.record(before, CompanyCatalogueActivity.state(link),
                        before == null ? ActivityAction.CREATED : ActivityAction.UPDATED,
                        "Affectation assistance : " + company.getNom(), "AGENCY_ASSISTANCE_ASSIGNMENT");
            } else {
                var company = insurers.findById(id)
                        .orElseThrow(() -> new BadRequestException("Compagnie inconnue."));
                var existing = insuranceLinks.findByAgenceIdAndCompagnieAssuranceId(agency.getId(), id);
                if (existing.isEmpty() && !change.actif()) continue;
                if (change.actif() && !Boolean.TRUE.equals(company.getActif())) {
                    throw new BadRequestException("Compagnie inactive : " + company.getNom());
                }
                var link = existing.orElseGet(() -> AgenceCompagnieAssurance.builder()
                        .agence(agency).compagnieAssurance(company).build());
                var before = existing.map(CompanyCatalogueActivity::state).orElse(null);
                link.setActif(change.actif());
                if (change.actif()) link.setCodeIntermediaire(code);
                insuranceLinks.save(link);
                activity.record(before, CompanyCatalogueActivity.state(link),
                        before == null ? ActivityAction.CREATED : ActivityAction.UPDATED,
                        "Affectation assurance : " + company.getNom(), "AGENCY_INSURANCE_ASSIGNMENT");
            }
        }
    }
}
