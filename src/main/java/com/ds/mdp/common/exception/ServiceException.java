package com.ds.mdp.common.exception;

/**
 * Base exception for service-level errors in the microservice patterns.
 */
public class ServiceException extends RuntimeException {

    private final String errorCode;
    private final String serviceName;

    public ServiceException(String message, String errorCode, String serviceName) {
        super(message);
        this.errorCode = errorCode;
        this.serviceName = serviceName;
    }

    public ServiceException(String message, String errorCode, String serviceName, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.serviceName = serviceName;
    }

    public String getErrorCode() { return errorCode; }
    public String getServiceName() { return serviceName; }
}
