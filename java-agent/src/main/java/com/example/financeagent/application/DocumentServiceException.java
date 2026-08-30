package com.example.financeagent.application;

public final class DocumentServiceException extends Exception {
    private final int statusCode;
    private final String responseBody;

    public DocumentServiceException(int statusCode, String responseBody) {
        super("文档服务请求失败，HTTP 状态码=" + statusCode);
        this.statusCode = statusCode;
        this.responseBody = responseBody;
    }

    public int statusCode() {
        return statusCode;
    }

    public String responseBody() {
        return responseBody;
    }
}
