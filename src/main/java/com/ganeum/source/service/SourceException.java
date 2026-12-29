package com.ganeum.source.service;

/** 메시지가 관리자에게 그대로 보이므로 서비스 키나 요청 주소를 넣지 않는다. */
public class SourceException extends RuntimeException {

    public SourceException(String message) {
        super(message);
    }

    public SourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
