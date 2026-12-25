package com.infraresolve.dto;

public class CsrfResponse {

    private final String token;
    private final String headerName;

    public CsrfResponse(String token, String headerName) {
        this.token = token;
        this.headerName = headerName;
    }

    public String getToken() {
        return token;
    }

    public String getHeaderName() {
        return headerName;
    }
}
