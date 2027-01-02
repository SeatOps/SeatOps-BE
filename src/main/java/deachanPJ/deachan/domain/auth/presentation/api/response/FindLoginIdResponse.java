package deachanPJ.deachan.domain.auth.presentation.api.response;

import deachanPJ.deachan.domain.auth.application.usecase.FoundAccount;

import java.util.List;

public record FindLoginIdResponse(List<Account> accounts) {

    public record Account(String username, String academyName) {
    }

    public static FindLoginIdResponse from(List<FoundAccount> found) {
        return new FindLoginIdResponse(found.stream()
                .map(account -> new Account(account.username(), account.academyName()))
                .toList());
    }
}
