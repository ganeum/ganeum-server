package com.ganeum.account.service;

import com.ganeum.account.GuestRecordMover;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuestMergeService {

    private final GuestTokenService guestTokenService;
    private final AccountRepository accountRepository;
    private final List<GuestRecordMover> guestRecordMovers;

    // SignupService와 같은 이유로 격리 수준을 낮춘다. 없는 비회원 토큰을 찾을 때 다른 계정의 추가를 막지 않는다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void mergeIntoMember(String guestToken, Long memberId) {
        guestTokenService.findValidGuestForUpdate(guestToken).ifPresent(guest -> moveAndDelete(guest, memberId));
    }

    private void moveAndDelete(Account guest, Long memberId) {
        guestRecordMovers.forEach(mover -> mover.moveGuestRecords(guest.getId(), memberId));
        accountRepository.delete(guest);
    }
}
