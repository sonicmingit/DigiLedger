package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.config.UploadProperties;
import com.digiledger.backend.integration.mtphotos.MtPhotosThumbnail;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.model.dto.asset.AssetDetailDTO;
import com.digiledger.backend.model.dto.asset.PurchaseDTO;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IntakeReviewTest {
    @Test void batchReturnsOnlyRequestedPageAndFlagsIncompleteRecords() {
        var mapper = mock(AssetMapper.class);
        var review = new IntakeReviewService(mapper, new ObjectMapper());
        var row = new AssetMapper.IntakeRow(7, "camera", null, "已出售", "[{\"url\":\"/oss/a/b\"}]",
                true, false, 1, true, false, true);
        when(mapper.inspectAssets("camera", 0, 2)).thenReturn(List.of(row, row));
        var page = review.inspect(" camera ", 0, 1);
        assertEquals(7L, page.nextAfterId());
        assertEquals(1, page.records().size());
        assertEquals(List.of("缺质保", "缺整机出售记录", "备注含待补", "缺封面", "疑似附件混入链接", "缺网页链接"),
                page.records().get(0).issues());
        when(mapper.inspectAssets(null, 7, 2)).thenReturn(List.of());
        assertNull(review.inspect(null, 7, 1).nextAfterId());
    }

    @Test void officialManualIsAReferenceLink() {
        var mapper = mock(AssetMapper.class);
        var row = new AssetMapper.IntakeRow(1, "watch", "v2", "使用中",
                "[{\"url\":\"https://example.org/guide.pdf\"}]", false, false, 1, false, false, false);
        when(mapper.inspectAssets(null, 0, 2)).thenReturn(List.of(row));
        var page = new IntakeReviewService(mapper, new ObjectMapper()).inspect(null, 0, 1);
        assertTrue(page.records().get(0).issues().isEmpty());
    }

    @Test void previewPadsWholeImageOrCentersSubjectAndGuardsSave() throws Exception {
        var original = new BufferedImage(300, 120, BufferedImage.TYPE_INT_RGB);
        var graphics = original.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(210, 30, 60, 60);
        graphics.dispose();
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(original, "png", bytes);
        var images = mock(OpenImageService.class);
        when(images.thumbnail(7)).thenReturn(new MtPhotosThumbnail(bytes.toByteArray(), "image/png"));
        var covers = new CoverPreviewService(null, images);
        var padded = ImageIO.read(new ByteArrayInputStream(covers.preview(7L, null, null).bytes()));
        assertEquals(300, padded.getHeight());
        assertEquals(Color.WHITE.getRGB(), padded.getRGB(10, 10));
        String box = "700,250,900,750";
        var preview = covers.preview(7L, null, box);
        var cropped = ImageIO.read(new ByteArrayInputStream(preview.bytes()));
        assertEquals(cropped.getWidth(), cropped.getHeight());
        assertTrue(new Color(cropped.getRGB(34, 34)).getRed() > 240);
        assertThrows(BizException.class, () -> covers.preview(7L, "https://example.org", box));
        assertThrows(BizException.class, () -> covers.preview(7L, null, "0,0,0,1000"));
        assertThrows(BizException.class, () -> covers.save(7L, null, null, preview.sha256()));
        verify(images, never()).store(any());
        covers.save(7L, null, box, preview.sha256());
        verify(images).store(preview.bytes());
    }

    @Test void onlyReadsImageAttachedToSelectedTransaction() {
        var files = mock(FileService.class);
        var storage = mock(StoragePathHelper.class);
        var images = new OpenImageService(null, files, storage, new UploadProperties());
        var asset = mock(AssetDetailDTO.class);
        var purchase = mock(PurchaseDTO.class);
        when(asset.purchases()).thenReturn(List.of(purchase));
        when(purchase.id()).thenReturn(12L);
        when(purchase.attachments()).thenReturn(List.of("https://example.org/file", "/oss/b/receipt.png"));
        assertThrows(BizException.class, () -> images.assetImage(asset, "purchase", 13L, 1));
        assertThrows(BizException.class, () -> images.assetImage(asset, "purchase", 12L, 0));
        verifyNoInteractions(files);
        when(storage.toObjectKey("/oss/b/receipt.png")).thenReturn("receipt.png");
        when(storage.toBrowserUrl("receipt.png")).thenReturn("/oss/b/receipt.png");
        when(files.download("receipt.png")).thenReturn(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
        assertEquals("image/png", images.assetImage(asset, "purchase", 12L, 1).contentType());
    }
}
