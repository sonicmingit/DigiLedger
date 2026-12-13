package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.service.impl.AssetCoverService;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class CoverPreviewService {
    private final AssetCoverService covers;
    private final OpenImageService images;

    public CoverPreviewService(AssetCoverService covers, OpenImageService images) {
        this.covers = covers;
        this.images = images;
    }

    public Preview preview(Long fileId, String url, String subject) {
        if ((fileId == null) == (url == null) || (url != null && url.isBlank())) {
            throw invalid("请提供一个图库文件 ID 或公开图片直链");
        }
        try {
            byte[] original = fileId != null ? images.thumbnail(fileId).content()
                    : covers.downloadRemoteImage(url).getBytes();
            byte[] jpeg = square(original, subject);
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jpeg));
            return new Preview(jpeg, digest);
        } catch (IOException ex) {
            throw invalid("无法读取封面，请改用 JPEG 或 PNG 原图");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public OpenImageService.StoredImage save(Long fileId, String url, String subject, String expectedHash) {
        Preview preview = preview(fileId, url, subject);
        if (!preview.sha256().equalsIgnoreCase(expectedHash)) {
            throw invalid("封面与已确认的预览不一致，请重新预览");
        }
        return images.store(preview.bytes());
    }

    static byte[] square(byte[] bytes, String subject) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid("无法解码图片，请使用 JPEG 或 PNG");
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > 24_000_000 || Math.max(width, height) > 16000) {
                    throw invalid("图片尺寸过大，请先缩小原图");
                }
                return render(reader.read(0), subject);
            } finally {
                reader.dispose();
            }
        }
    }

    private static byte[] render(BufferedImage image, String subject) throws IOException {
        int width = image.getWidth();
        int height = image.getHeight();
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        double side = Math.max(width, height);
        if (subject != null) {
            if (!subject.matches("[0-9]{1,4}(,[0-9]{1,4}){3}")) throw invalid("主体框格式为 左,上,右,下");
            String[] parts = subject.split(",");
            int left = Integer.parseInt(parts[0]);
            int top = Integer.parseInt(parts[1]);
            int right = Integer.parseInt(parts[2]);
            int bottom = Integer.parseInt(parts[3]);
            if (left >= right || top >= bottom || right > 1000 || bottom > 1000) {
                throw invalid("主体框需在 0–1000 范围内且宽高为正");
            }
            centerX = (left + right) * width / 2000.0;
            centerY = (top + bottom) * height / 2000.0;
            side = Math.max((right - left) * width, (bottom - top) * height) / 1000.0 * 1.12;
        }
        int size = Math.min(1024, (int) Math.ceil(side));
        double scale = size / side;
        var result = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        var graphics = result.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, size, size);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.translate(size / 2.0 - centerX * scale, size / 2.0 - centerY * scale);
            graphics.scale(scale, scale);
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(result, "jpeg", output);
        return output.toByteArray();
    }

    private static BizException invalid(String message) {
        return new BizException(ErrorCode.VALIDATION_ERROR, message);
    }

    public record Preview(byte[] bytes, String sha256) {}
}
