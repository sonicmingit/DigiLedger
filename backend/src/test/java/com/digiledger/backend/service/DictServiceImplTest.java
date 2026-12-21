package com.digiledger.backend.service;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.AssetTagMapMapper;
import com.digiledger.backend.mapper.DictBrandMapper;
import com.digiledger.backend.mapper.DictCategoryMapper;
import com.digiledger.backend.mapper.DictPlatformMapper;
import com.digiledger.backend.mapper.DictTagMapper;
import com.digiledger.backend.mapper.MembershipRecordMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.mapper.WishlistTagMapMapper;
import com.digiledger.backend.model.dto.dict.BrandDTO;
import com.digiledger.backend.model.dto.dict.BrandRequest;
import com.digiledger.backend.model.dto.dict.CategoryRequest;
import com.digiledger.backend.model.dto.dict.PlatformDTO;
import com.digiledger.backend.model.dto.dict.PlatformRequest;
import com.digiledger.backend.model.dto.dict.TagRequest;
import com.digiledger.backend.model.entity.DictBrand;
import com.digiledger.backend.model.entity.DictCategory;
import com.digiledger.backend.model.entity.DictPlatform;
import com.digiledger.backend.model.entity.DictTag;
import com.digiledger.backend.service.impl.DictServiceImpl;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.StoragePathHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典服务品牌与平台图标处理单元测试。
 */
class DictServiceImplTest {

    private DictBrandMapper dictBrandMapper;
    private DictPlatformMapper dictPlatformMapper;
    private DictCategoryMapper dictCategoryMapper;
    private DictTagMapper dictTagMapper;
    private DictIconHelper dictIconHelper;
    private DictServiceImpl dictService;

    @BeforeEach
    void setUp() {
        dictBrandMapper = mock(DictBrandMapper.class);
        dictPlatformMapper = mock(DictPlatformMapper.class);
        dictCategoryMapper = mock(DictCategoryMapper.class);
        dictTagMapper = mock(DictTagMapper.class);
        StorageProperties storageProperties = new StorageProperties();
        storageProperties.setBucket("digiledger");
        storageProperties.setEndpoint("http://minio:9000");
        StoragePathHelper storagePathHelper = new StoragePathHelper(storageProperties);
        dictIconHelper = new DictIconHelper(storagePathHelper);
        dictService = new DictServiceImpl(
                dictCategoryMapper,
                dictPlatformMapper,
                dictTagMapper,
                dictBrandMapper,
                mock(AssetMapper.class),
                mock(PurchaseMapper.class),
                mock(SaleMapper.class),
                mock(MembershipRecordMapper.class),
                mock(AssetTagMapMapper.class),
                mock(WishlistTagMapMapper.class),
                mock(WishlistMapper.class),
                dictIconHelper
        );
    }

    @Test
    void createCategoryAppendsToSiblingEndWhenSortOmitted() {
        DictCategory parent = new DictCategory();
        parent.setId(1L);
        parent.setLevel(1);
        when(dictCategoryMapper.findById(1L)).thenReturn(parent);
        when(dictCategoryMapper.countByNameAndParent(1L, "微单", null)).thenReturn(0L);
        // 同级已有 10、20、30，末尾应为 40，而不是旧逻辑的 0。
        when(dictCategoryMapper.maxSortByParent(1L)).thenReturn(30);

        CategoryRequest request = new CategoryRequest();
        request.setName("微单");
        request.setParentId(1L);

        dictService.createCategory(request);

        ArgumentCaptor<DictCategory> captor = ArgumentCaptor.forClass(DictCategory.class);
        verify(dictCategoryMapper).insert(captor.capture());
        assertEquals(40, captor.getValue().getSort());
        assertEquals(2, captor.getValue().getLevel());
    }

    @Test
    void createCategoryUsesZeroWhenNoSiblingExists() {
        when(dictCategoryMapper.countByNameAndParent(null, "穿戴", null)).thenReturn(0L);
        when(dictCategoryMapper.maxSortByParent(null)).thenReturn(null);

        CategoryRequest request = new CategoryRequest();
        request.setName("穿戴");

        dictService.createCategory(request);

        ArgumentCaptor<DictCategory> captor = ArgumentCaptor.forClass(DictCategory.class);
        verify(dictCategoryMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getSort());
        assertEquals(1, captor.getValue().getLevel());
    }

    @Test
    void createCategoryHonoursExplicitSort() {
        when(dictCategoryMapper.countByNameAndParent(null, "相机", null)).thenReturn(0L);
        when(dictCategoryMapper.maxSortByParent(null)).thenReturn(100);

        CategoryRequest request = new CategoryRequest();
        request.setName("相机");
        request.setSort(5);

        dictService.createCategory(request);

        ArgumentCaptor<DictCategory> captor = ArgumentCaptor.forClass(DictCategory.class);
        verify(dictCategoryMapper).insert(captor.capture());
        assertEquals(5, captor.getValue().getSort());
    }

    @Test
    void createTagAppendsToSiblingEndWhenSortOmitted() {
        when(dictTagMapper.countByNameAndParent(null, "常用", null)).thenReturn(0L);
        when(dictTagMapper.maxSortByParent(null)).thenReturn(20);

        TagRequest request = new TagRequest();
        request.setName("常用");

        dictService.createTag(request);

        ArgumentCaptor<DictTag> captor = ArgumentCaptor.forClass(DictTag.class);
        verify(dictTagMapper).insert(captor.capture());
        assertEquals(30, captor.getValue().getSort());
    }

    @Test
    void updateCategoryKeepsSortWhenOmittedAndResetsLevelOnReparent() {
        DictCategory existing = new DictCategory();
        existing.setId(2L);
        existing.setName("微单");
        existing.setParentId(1L);
        existing.setLevel(2);
        existing.setSort(30);
        DictCategory root = new DictCategory();
        root.setId(1L);
        root.setLevel(1);
        when(dictCategoryMapper.findAll()).thenReturn(List.of(root, existing));
        when(dictCategoryMapper.countByNameAndParent(null, "微单", 2L)).thenReturn(0L);

        // 省略 sort 时保留原排序值，不能被重置为 0。
        CategoryRequest request = new CategoryRequest();
        request.setName("微单");
        dictService.updateCategory(2L, request);

        ArgumentCaptor<DictCategory> captor = ArgumentCaptor.forClass(DictCategory.class);
        verify(dictCategoryMapper).update(captor.capture());
        assertEquals(30, captor.getValue().getSort());
        assertEquals(1, captor.getValue().getLevel());
    }

    @Test
    void createAndListBrandSupportsPresetAndOssIcon() {
        when(dictBrandMapper.countByName("苹果", null)).thenReturn(0L);
        when(dictBrandMapper.insert(any(DictBrand.class))).thenAnswer(invocation -> {
            DictBrand brand = invocation.getArgument(0);
            brand.setId(11L);
            return 1;
        });

        BrandRequest presetRequest = new BrandRequest();
        presetRequest.setName("苹果");
        presetRequest.setAlias("Apple");
        presetRequest.setInitial("A");
        presetRequest.setIcon("  PRESET:brand/Apple  ");
        presetRequest.setSort(10);

        Long createdId = dictService.createBrand(presetRequest);
        assertEquals(11L, createdId);

        ArgumentCaptor<DictBrand> captor = ArgumentCaptor.forClass(DictBrand.class);
        verify(dictBrandMapper).insert(captor.capture());
        assertEquals("preset:brand/apple", captor.getValue().getIcon());

        DictBrand presetBrand = new DictBrand();
        presetBrand.setId(11L);
        presetBrand.setName("苹果");
        presetBrand.setIcon("preset:brand/apple");
        presetBrand.setSort(10);

        DictBrand ossBrand = new DictBrand();
        ossBrand.setId(12L);
        ossBrand.setName("小众客制化");
        ossBrand.setIcon("dict-icons/2026-12-16/custom.png");
        ossBrand.setSort(20);

        when(dictBrandMapper.findAll()).thenReturn(List.of(presetBrand, ossBrand));

        List<BrandDTO> brands = dictService.listBrands();
        assertEquals(2, brands.size());
        assertEquals("preset:brand/apple", brands.get(0).icon());
        assertEquals("/oss/digiledger/dict-icons/2026-12-16/custom.png", brands.get(1).icon());
    }

    @Test
    void updatePreservesIconWhenOmittedAndClearsOnlyOnExplicitBlank() {
        DictBrand existingBrand = new DictBrand();
        existingBrand.setId(21L);
        existingBrand.setName("索尼");
        existingBrand.setIcon("preset:brand/sony");
        when(dictBrandMapper.findById(21L)).thenReturn(existingBrand);
        when(dictBrandMapper.countByName("索尼", 21L)).thenReturn(0L);

        // 旧客户端仅更新排序且省略 icon（null）时，保留已有图标
        BrandRequest legacyUpdate = new BrandRequest();
        legacyUpdate.setName("索尼");
        legacyUpdate.setSort(15);
        dictService.updateBrand(21L, legacyUpdate);
        assertEquals("preset:brand/sony", existingBrand.getIcon());

        // 显式传空字符串时清空图标
        BrandRequest clearUpdate = new BrandRequest();
        clearUpdate.setName("索尼");
        clearUpdate.setIcon("");
        clearUpdate.setSort(15);
        dictService.updateBrand(21L, clearUpdate);
        assertNull(existingBrand.getIcon());
    }

    @Test
    void updatePlatformNormalizesOssUrlStrippingQueryAndFragment() {
        DictPlatform existing = new DictPlatform();
        existing.setId(5L);
        existing.setName("自定义渠道");
        existing.setIcon("preset:platform/jd");
        when(dictPlatformMapper.findById(5L)).thenReturn(existing);
        when(dictPlatformMapper.countByName("自定义渠道", 5L)).thenReturn(0L);

        // 省略 icon 时保留原图标
        PlatformRequest omitRequest = new PlatformRequest();
        omitRequest.setName("自定义渠道");
        omitRequest.setLink("https://shop.example.com");
        omitRequest.setSort(5);
        dictService.updatePlatform(5L, omitRequest);
        assertEquals("preset:platform/jd", existing.getIcon());

        // 带查询串与片段的同源 OSS URL 会剥离后缀并存为干净 objectKey
        PlatformRequest ossRequest = new PlatformRequest();
        ossRequest.setName("自定义渠道");
        ossRequest.setLink("https://shop.example.com");
        ossRequest.setIcon("/oss/digiledger/dict-icons/2026-12-16/shop.webp?v=2#preview");
        ossRequest.setSort(5);

        dictService.updatePlatform(5L, ossRequest);
        assertEquals("dict-icons/2026-12-16/shop.webp", existing.getIcon());

        // 显式传空白字符串清空
        PlatformRequest clearRequest = new PlatformRequest();
        clearRequest.setName("自定义渠道");
        clearRequest.setIcon("   ");
        clearRequest.setSort(5);
        dictService.updatePlatform(5L, clearRequest);
        assertNull(existing.getIcon());

        DictPlatform stored = new DictPlatform();
        stored.setId(6L);
        stored.setName("京东");
        stored.setIcon("preset:platform/jd");
        stored.setSort(10);
        when(dictPlatformMapper.findAll()).thenReturn(List.of(stored));

        List<PlatformDTO> platforms = dictService.listPlatforms();
        assertEquals(1, platforms.size());
        assertEquals("preset:platform/jd", platforms.get(0).icon());
    }

    @Test
    void rejectsWrongGroupUnsafeSchemeAndTraversalPaths() {
        when(dictBrandMapper.countByName("测试品牌", null)).thenReturn(0L);

        for (String invalidIcon : List.of(
                "preset:platform/jd",
                "preset:brand/bad_slug!",
                "javascript:alert(1)",
                "data:image/svg+xml,<svg/>",
                "file:///etc/passwd",
                "//evil.example.com/a.png",
                "../secret/logo.png",
                "dict-icons\\evil.png"
        )) {
            BrandRequest badRequest = new BrandRequest();
            badRequest.setName("测试品牌");
            badRequest.setIcon(invalidIcon);
            assertThrows(BizException.class, () -> dictService.createBrand(badRequest),
                    "应拒绝非法图标值: " + invalidIcon);
        }

        assertNull(dictIconHelper.extractOssObjectKey("preset:brand/apple"));
        assertNull(dictIconHelper.extractOssObjectKey("https://cdn.example.com/logo.png"));
        assertEquals("dict-icons/2026-12-16/logo.png",
                dictIconHelper.extractOssObjectKey("/oss/digiledger/dict-icons/2026-12-16/logo.png?t=1"));
        assertEquals("dict-icons/2026-12-16/logo.png",
                dictIconHelper.extractOssObjectKey("http://minio:9000/digiledger/dict-icons/2026-12-16/logo.png?x=1#a"));
    }
}
