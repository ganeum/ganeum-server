package com.ganeum.bookmark.service;

import com.ganeum.account.GuestRecordMover;
import com.ganeum.bookmark.repository.command.BookmarkItemRepository;
import com.ganeum.bookmark.repository.command.BookmarkProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuestBookmarkMover implements GuestRecordMover {

    private final BookmarkItemRepository bookmarkItemRepository;
    private final BookmarkProductRepository bookmarkProductRepository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void moveGuestRecords(long guestAccountId, long memberAccountId) {
        bookmarkItemRepository.moveExceptDuplicates(guestAccountId, memberAccountId);
        bookmarkItemRepository.deleteAllByAccountId(guestAccountId);
        bookmarkProductRepository.moveExceptDuplicates(guestAccountId, memberAccountId);
        bookmarkProductRepository.deleteAllByAccountId(guestAccountId);
    }
}
