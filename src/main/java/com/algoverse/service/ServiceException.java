package com.algoverse.service;

/**
 * Domain exception carrying an HTTP status code and machine-readable error code for JSON API responses.
 */
public class ServiceException extends RuntimeException {
    public final int status;
    public final String code;

    public ServiceException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
