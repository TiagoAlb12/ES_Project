package es.backend.dto;

import lombok.Data;

@Data
public class SetTraitRequest {
    private String traitKey;
    private Object traitValue;
}