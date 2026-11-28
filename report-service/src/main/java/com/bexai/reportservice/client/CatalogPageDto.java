package com.bexai.reportservice.client;

import java.util.List;

import org.apache.poi.ss.formula.functions.T;

import lombok.Data;

@Data
public class CatalogPageDto<T> {
    private List<T> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
}
