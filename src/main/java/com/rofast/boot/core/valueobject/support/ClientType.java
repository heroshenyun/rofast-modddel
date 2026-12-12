package com.rofast.boot.core.valueobject.support;

/**
 * This enumeration class is used to represent the type of the source client of the request.
 */
public enum ClientType {
    /**
     * This enumeration value indicates that the request is from within the system or a service of the same microservice
     * architecture.
     */
    MicroSvc,
    /**
     * This enumeration value indicates that the request comes from outside the system or the microservice architecture.
     */
    External
}
