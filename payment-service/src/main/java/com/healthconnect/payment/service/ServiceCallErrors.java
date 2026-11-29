package com.healthconnect.payment.service;

import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

final class ServiceCallErrors {

    private ServiceCallErrors() {}

    static <T> T call(String serviceName, Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        serviceName + " record was not found.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    serviceName + " service could not verify the request.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    serviceName + " service is unavailable.", exception);
        }
    }
}
