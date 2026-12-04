package com.assurance.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RecalculTarifsBrouillonRequest {
    private Long grilleTarifaireId;

    @Size(max = 64)
    private String empreinte;
}
