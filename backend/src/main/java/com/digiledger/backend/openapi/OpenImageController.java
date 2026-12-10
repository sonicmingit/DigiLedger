package com.digiledger.backend.openapi;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchResponse;
import jakarta.validation.constraints.Min;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.io.IOException;

@RestController
@Validated
@RequestMapping("/api/open/v1/images")
public class OpenImageController {
    private final OpenImageService images;

    public OpenImageController(OpenImageService images) {
        this.images = images;
    }

    @GetMapping("/mtphotos/search")
    public ApiResponse<MtPhotosSearchResponse> search(@RequestParam("query") String query,
            @RequestParam(name = "mode", defaultValue = "KEYWORD") String mode,
            @RequestParam(name = "page", defaultValue = "1") int page) {
        return ApiResponse.success(images.search(query, mode, page));
    }

    @GetMapping("/mtphotos/thumbnail/{id}")
    public ResponseEntity<byte[]> thumbnail(@PathVariable("id") @Min(1) long id) {
        var thumbnail = images.thumbnail(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(thumbnail.contentType()))
                .body(thumbnail.content());
    }

    @PostMapping("/mtphotos/import/{id}")
    public ApiResponse<OpenImageService.StoredImage> importPhoto(@PathVariable("id") @Min(1) long id) {
        return ApiResponse.success(images.importPhoto(id));
    }

    @PostMapping(path = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<OpenImageService.StoredImage> upload(@RequestPart("file") MultipartFile file) throws IOException {
        return ApiResponse.success(images.upload(file));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> tooLarge() {
        return ResponseEntity.status(413).body(ApiResponse.failure(ErrorCode.FILE_TOO_LARGE));
    }

    @ExceptionHandler({MissingServletRequestPartException.class, org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ApiResponse<Void> invalidInput() {
        return ApiResponse.failure(ErrorCode.VALIDATION_ERROR, "请求参数无效");
    }
}
