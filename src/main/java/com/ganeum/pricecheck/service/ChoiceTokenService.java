package com.ganeum.pricecheck.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.token.OpaqueToken;
import com.ganeum.pricecheck.entity.ChoiceToken;
import com.ganeum.pricecheck.entity.ChoiceTokenKind;
import com.ganeum.pricecheck.repository.command.ChoiceTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class ChoiceTokenService {

    private static final String TOKEN_PREFIX = "ct_";
    private static final Duration LIFETIME = Duration.ofMinutes(10);

    private final ChoiceTokenRepository choiceTokenRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public String issue(long accountId, ChoiceState state) {
        String token = OpaqueToken.generate(TOKEN_PREFIX);
        Instant now = clock.instant();
        choiceTokenRepository.save(ChoiceToken.create(
                ChoiceTokenKind.CHOICE,
                OpaqueToken.hash(token),
                accountId,
                jsonMapper.writeValueAsString(state),
                now,
                now.plus(LIFETIME)));
        return token;
    }

    public ChoiceState use(long accountId, String token) {
        byte[] tokenHash = OpaqueToken.hash(token);
        if (choiceTokenRepository.markUsed(tokenHash, ChoiceTokenKind.CHOICE, accountId, clock.instant()) == 0) {
            throw new ApiException(ErrorCode.CHOICE_EXPIRED);
        }
        return jsonMapper.readValue(choiceTokenRepository.findState(tokenHash), ChoiceState.class);
    }
}
