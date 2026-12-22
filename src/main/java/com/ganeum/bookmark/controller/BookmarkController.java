package com.ganeum.bookmark.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.bookmark.dto.BookmarkAddResult;
import com.ganeum.bookmark.dto.BookmarkItemRequest;
import com.ganeum.bookmark.dto.BookmarkListResponse;
import com.ganeum.bookmark.dto.BookmarkProductRequest;
import com.ganeum.bookmark.dto.BookmarkResponse;
import com.ganeum.bookmark.service.BookmarkService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/bookmarks")
@RequiredArgsConstructor
public class BookmarkController {

    private final BookmarkService bookmarkService;

    @GetMapping("/items")
    public ResponseEntity<BookmarkListResponse> getItems(
            @AuthenticationPrincipal LoginAccount account,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(bookmarkService.getItems(account.accountId(), cursor, limit));
    }

    @GetMapping("/products")
    public ResponseEntity<BookmarkListResponse> getProducts(
            @AuthenticationPrincipal LoginAccount account,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(bookmarkService.getProducts(account.accountId(), cursor, limit));
    }

    @PostMapping("/items")
    public ResponseEntity<BookmarkResponse> addItem(
            @AuthenticationPrincipal LoginAccount account, @Valid @RequestBody BookmarkItemRequest request) {
        return respond(bookmarkService.addItem(account.accountId(), request));
    }

    @PostMapping("/products")
    public ResponseEntity<BookmarkResponse> addProduct(
            @AuthenticationPrincipal LoginAccount account, @Valid @RequestBody BookmarkProductRequest request) {
        return respond(bookmarkService.addProduct(account.accountId(), request));
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<Void> deleteItem(@AuthenticationPrincipal LoginAccount account, @PathVariable long id) {
        bookmarkService.deleteItem(account.accountId(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<Void> deleteProduct(@AuthenticationPrincipal LoginAccount account, @PathVariable long id) {
        bookmarkService.deleteProduct(account.accountId(), id);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<BookmarkResponse> respond(BookmarkAddResult result) {
        BookmarkResponse bookmark = result.bookmark();
        if (!result.created()) {
            return ResponseEntity.ok(bookmark);
        }
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequestUri()
                        .path("/{id}")
                        .buildAndExpand(bookmark.id())
                        .toUri())
                .body(bookmark);
    }
}
