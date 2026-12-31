package com.openbank.transfer.service;

import com.openbank.common.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

@Component
public class AccountClient {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String accountServiceUrl;
    private final String internalToken;

    public AccountClient(
            @Value("${openbank.clients.account-service-url}") String accountServiceUrl,
            @Value("${openbank.security.internal-token:dev-only-openbank-internal-token}") String internalToken
    ) {
        this.accountServiceUrl = accountServiceUrl;
        this.internalToken = internalToken;
    }

    public AccountLookupResponse findByUser(UUID userId) {
        return get(accountServiceUrl + "/internal/accounts/user/" + userId);
    }

    public AccountLookupResponse findById(UUID accountId) {
        return get(accountServiceUrl + "/internal/accounts/" + accountId);
    }

    private AccountLookupResponse get(String url) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Token", internalToken);
            AccountLookupResponse response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    AccountLookupResponse.class
            ).getBody();
            if (response == null) {
                throw ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found");
            }
            return response;
        } catch (HttpClientErrorException.NotFound exception) {
            throw ApiException.notFound("ACCOUNT_NOT_FOUND", "Account not found");
        } catch (ResourceAccessException exception) {
            throw new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "Account service unavailable");
        }
    }
}
