package com.digiledger.backend.openapi;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.asset.CoverSuggestionDTO;
import com.digiledger.backend.service.impl.CoverSuggestionService;
import jakarta.validation.constraints.*;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/open/v1")
public class OpenIntakeController {
    private final IntakeReviewService reviews;
    private final CoverSuggestionService suggestions;
    private final CoverPreviewService covers;

    public OpenIntakeController(IntakeReviewService reviews, CoverSuggestionService suggestions, CoverPreviewService covers) {
        this.reviews = reviews;
        this.suggestions = suggestions;
        this.covers = covers;
    }

    @GetMapping("/assets/inspect")
    public ApiResponse<IntakeReviewService.Page> inspect(
            @RequestParam(name = "keyword", required = false) @Size(max = 200) String keyword,
            @RequestParam(name = "after_id", defaultValue = "0") @Min(0) long afterId,
            @RequestParam(name = "page_size", defaultValue = "50") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(reviews.inspect(keyword, afterId, pageSize));
    }

    @GetMapping("/images/cover-search")
    public ApiResponse<List<CoverSuggestionDTO>> search(
            @RequestParam("query") @NotBlank @Size(max = 200) String query) {
        return ApiResponse.success(suggestions.searchByKeyword(query));
    }

    @GetMapping("/images/cover-preview")
    public ResponseEntity<byte[]> preview(
            @RequestParam(name = "file_id", required = false) @Min(1) Long fileId,
            @RequestParam(name = "url", required = false) @Size(max = 2048) String url,
            @RequestParam(name = "subject", required = false) @Size(max = 19) String subject) {
        var preview = covers.preview(fileId, url, subject);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG)
                .header("X-Cover-SHA256", preview.sha256()).body(preview.bytes());
    }
}
