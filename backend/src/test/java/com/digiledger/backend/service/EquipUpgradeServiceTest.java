package com.digiledger.backend.service;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.EquipUpgradeLinkMapper;
import com.digiledger.backend.mapper.EquipUpgradeNodeMapper;
import com.digiledger.backend.mapper.EquipUpgradeRouteMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeLinkRequest;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeMembership;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeNodeRequest;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeRouteRequest;
import com.digiledger.backend.model.dto.upgrade.UpgradeGraphLinkDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradeGraphNodeDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradePredecessorRequest;
import com.digiledger.backend.model.dto.upgrade.UpgradeRelationTypeRequest;
import com.digiledger.backend.model.dto.upgrade.UpgradeRouteGraphDTO;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.EquipUpgradeLink;
import com.digiledger.backend.model.entity.EquipUpgradeNode;
import com.digiledger.backend.model.entity.EquipUpgradeRoute;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.model.entity.Sale;
import com.digiledger.backend.model.entity.WishlistItem;
import com.digiledger.backend.service.impl.EquipUpgradeServiceImpl;
import com.digiledger.backend.util.StoragePathHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 覆盖存量布局、关系编辑及单边金额的服务回归测试。 */
class EquipUpgradeServiceTest {

    private static final Long ROUTE_ID = 1L;

    private final EquipUpgradeRouteMapper routes = mock(EquipUpgradeRouteMapper.class);
    private final EquipUpgradeNodeMapper nodes = mock(EquipUpgradeNodeMapper.class);
    private final EquipUpgradeLinkMapper links = mock(EquipUpgradeLinkMapper.class);
    private final AssetMapper assets = mock(AssetMapper.class);
    private final PurchaseMapper purchases = mock(PurchaseMapper.class);
    private final SaleMapper sales = mock(SaleMapper.class);
    private final WishlistMapper wishlist = mock(WishlistMapper.class);
    private final Map<Long, EquipUpgradeNode> savedNodes = new LinkedHashMap<>();
    private final Map<Long, EquipUpgradeLink> savedLinks = new LinkedHashMap<>();
    private final EquipUpgradeService service = new EquipUpgradeServiceImpl(routes, nodes, links, assets, purchases,
            sales, wishlist, mock(StoragePathHelper.class));

    private long nextNodeId = 100L;
    private long nextLinkId = 200L;

    @BeforeEach
    void setUp() {
        EquipUpgradeRoute route = new EquipUpgradeRoute();
        route.setId(ROUTE_ID);
        route.setStatus("ACTIVE");
        when(routes.findById(ROUTE_ID)).thenReturn(route);
        when(routes.findByIdForUpdate(ROUTE_ID)).thenReturn(route);

        when(nodes.findByRouteId(ROUTE_ID)).thenAnswer(call ->
                savedNodes.values().stream().map(this::copyNode).toList());
        when(links.findByRouteId(ROUTE_ID)).thenAnswer(call ->
                savedLinks.values().stream().map(this::copyLink).toList());
        when(nodes.insert(any())).thenAnswer(call -> {
            EquipUpgradeNode node = call.getArgument(0);
            node.setId(++nextNodeId);
            savedNodes.put(node.getId(), copyNode(node));
            return 1;
        });
        when(nodes.update(any())).thenAnswer(call -> {
            EquipUpgradeNode node = call.getArgument(0);
            EquipUpgradeNode saved = savedNodes.get(node.getId());
            saved.setMainline(node.getMainline());
            saved.setLabel(node.getLabel());
            return 1;
        });
        when(nodes.updateLayout(any())).thenAnswer(call -> {
            EquipUpgradeNode node = call.getArgument(0);
            savedNodes.put(node.getId(), copyNode(node));
            return 1;
        });
        when(nodes.softDelete(anyLong())).thenAnswer(call -> {
            savedNodes.remove(call.getArgument(0));
            return 1;
        });
        when(links.insert(any())).thenAnswer(call -> {
            EquipUpgradeLink link = call.getArgument(0);
            link.setId(++nextLinkId);
            savedLinks.put(link.getId(), copyLink(link));
            return 1;
        });
        when(links.softDelete(anyLong())).thenAnswer(call -> {
            savedLinks.remove(call.getArgument(0));
            return 1;
        });
        when(links.updateRelationType(anyLong(), anyLong(), any())).thenAnswer(call -> {
            savedLinks.get(call.getArgument(1)).setRelationType(call.getArgument(2));
            return 1;
        });
        when(assets.findByIds(any())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            return ids.stream().map(this::asset).toList();
        });
    }

    @Test
    void readsLegacyGraphWithoutWritesThenReparentsAndInsertsOnTheRight() {
        seedLegacyNode(1L, 1, 0, true);
        seedLegacyNode(2L, 1, 1, false);
        seedLegacyNode(3L, 2, 0, true);
        seedLegacyNode(4L, 3, 0, true);
        seedLink(11L, 1L, 2L, "ALTERNATIVE");
        seedLink(12L, 1L, 3L, "SEQUENCE");
        seedLink(13L, 3L, 4L, "SEQUENCE");
        purchase(1L, "100", LocalDate.of(2025, 1, 1));
        purchase(2L, "130", LocalDate.of(2025, 2, 1));
        purchase(3L, "250", LocalDate.of(2025, 3, 1));
        purchase(4L, "180", LocalDate.of(2025, 4, 1));
        sale(2L, "80");

        UpgradeRouteGraphDTO legacy = service.getRouteGraph(ROUTE_ID);
        assertThat(service.getRouteGraph(ROUTE_ID)).isEqualTo(legacy);
        assertThat(node(legacy, 1L).laneId()).isEqualTo(node(legacy, 4L).laneId());
        assertThat(node(legacy, 2L).laneOrder()).isEqualTo(1);
        assertThat(legacy.links()).extracting(UpgradeGraphLinkDTO::linkId).containsExactly(11L, 12L, 13L);
        assertThat(savedNodes.get(1L).getLaneId()).isNull();
        verify(nodes, never()).updateLayout(any());

        service.changePredecessor(ROUTE_ID, 4L, new UpgradePredecessorRequest(2L, false, 13L, null));
        service.changeRelationType(ROUTE_ID, 11L, new UpgradeRelationTypeRequest("PARALLEL"));
        UpgradeRouteGraphDTO moved = service.getRouteGraph(ROUTE_ID);
        assertThat(node(moved, 4L).level()).isEqualTo(node(moved, 3L).level());
        assertThat(node(moved, 4L).laneId()).isEqualTo(node(moved, 2L).laneId());
        assertThat(node(moved, 1L).assetStatus()).isEqualTo("使用中");
        assertThat(node(moved, 2L).sold()).isTrue();
        assertThat(edge(moved, 1L, 3L)).isEqualTo(edge(legacy, 1L, 3L));
        assertThat(edge(moved, 2L, 4L).replacementNetOutflow()).isEqualByComparingTo("100.00");
        assertThat(edge(moved, 1L, 2L).relationType()).isEqualTo("PARALLEL");
        assertThat(edge(moved, 1L, 2L).linkId()).isEqualTo(11L);
        assertThat(edge(moved, 1L, 2L).purchasePriceDelta()).isNull();
        assertThat(moved.links()).extracting(UpgradeGraphLinkDTO::linkId).doesNotContain(13L);
        assertThat(moved.actualSummary().totalIncome()).isEqualByComparingTo("80.00");
        assertThat(moved.actualSummary().assetCount()).isEqualTo(4);

        EquipUpgradeNodeRequest insertion = planned(2L, "AFTER");
        insertion.setInsertLinkId(edge(moved, 2L, 4L).linkId());
        Long inserted = service.addNode(ROUTE_ID, insertion);
        UpgradeRouteGraphDTO graph = service.getRouteGraph(ROUTE_ID);
        assertThat(node(graph, inserted).laneId()).isEqualTo(node(graph, 4L).laneId());
        assertThat(node(graph, 4L).level()).isEqualTo(3);
        assertThat(node(graph, 3L).level()).isEqualTo(2);
        assertThat(edge(graph, 1L, 3L)).isEqualTo(edge(legacy, 1L, 3L));
        assertThat(edge(graph, inserted, 4L).calculationStatus()).isEqualTo("PLAN_OR_DATA_INCOMPLETE");
    }

    @Test
    void requiresReviewedSuccessorAndKeepsTheMovedSuffixWhenInserted() {
        Long left = service.addNode(ROUTE_ID, planned(null, null));
        Long moved = service.addNode(ROUTE_ID, planned(left, "AFTER"));
        Long tail = service.addNode(ROUTE_ID, planned(moved, "AFTER"));
        Long right = service.addNode(ROUTE_ID, planned(left, "ALTERNATIVE"));
        Long rightNext = service.addNode(ROUTE_ID, planned(right, "AFTER"));
        UpgradeRouteGraphDTO before = service.getRouteGraph(ROUTE_ID);
        Long oldEdgeId = edge(before, left, moved).linkId();
        Long targetEdgeId = edge(before, right, rightNext).linkId();

        assertThatThrownBy(() -> service.changePredecessor(ROUTE_ID, moved,
                new UpgradePredecessorRequest(right, false, oldEdgeId, null))).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.changePredecessor(ROUTE_ID, moved,
                new UpgradePredecessorRequest(right, true, oldEdgeId, oldEdgeId))).isInstanceOf(BizException.class);
        assertThat(service.getRouteGraph(ROUTE_ID)).isEqualTo(before);

        service.changePredecessor(ROUTE_ID, moved, new UpgradePredecessorRequest(right, true, oldEdgeId, targetEdgeId));
        UpgradeRouteGraphDTO after = service.getRouteGraph(ROUTE_ID);
        assertThat(node(after, tail).laneId()).isEqualTo(node(after, right).laneId());
        assertThat(node(after, rightNext).level()).isEqualTo(4);
        assertThat(edge(after, moved, tail).linkId()).isEqualTo(edge(before, moved, tail).linkId());
        assertThat(edge(after, tail, rightNext)).isNotNull();
        assertThat(after.links()).extracting(UpgradeGraphLinkDTO::linkId).doesNotContain(oldEdgeId, targetEdgeId);

        service.deleteNode(ROUTE_ID, moved, true);
        UpgradeRouteGraphDTO reconnected = service.getRouteGraph(ROUTE_ID);
        assertThat(edge(reconnected, right, tail)).isNotNull();
        assertThat(node(reconnected, rightNext).laneId()).isEqualTo(node(reconnected, tail).laneId());
    }

    @Test
    void rejectsEqualityCycleAndReversedHorizontalDuplicate() {
        Long first = service.addNode(ROUTE_ID, planned(null, null));
        Long next = service.addNode(ROUTE_ID, planned(first, "AFTER"));
        Long peer = service.addNode(ROUTE_ID, planned(first, "ALTERNATIVE"));
        int linkCount = savedLinks.size();

        assertThatThrownBy(() -> service.addLink(ROUTE_ID, link(next, peer, "PARALLEL")))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.addLink(ROUTE_ID, link(peer, first, "PARALLEL")))
                .isInstanceOf(BizException.class);
        assertThat(savedLinks).hasSize(linkCount);
    }

    @Test
    void editingLegacyMainlineFlagKeepsTheDerivedDeviceColumns() {
        seedLegacyNode(2L, 1, 0, true);
        seedLegacyNode(1L, 1, 0, false);
        seedLink(11L, 2L, 1L, "ALTERNATIVE");
        when(assets.findById(1L)).thenReturn(asset(1L));
        UpgradeRouteGraphDTO before = service.getRouteGraph(ROUTE_ID);

        EquipUpgradeNodeRequest edit = new EquipUpgradeNodeRequest();
        edit.setNodeType("ASSET");
        edit.setAssetId(1L);
        edit.setMainline(true);
        service.updateNode(ROUTE_ID, 1L, edit);
        UpgradeRouteGraphDTO after = service.getRouteGraph(ROUTE_ID);

        assertThat(node(after, 1L).mainline()).isTrue();
        assertThat(node(after, 1L).laneOrder()).isEqualTo(node(before, 1L).laneOrder()).isEqualTo(1);
        assertThat(node(after, 2L).laneOrder()).isEqualTo(0);
        assertThat(after.links()).isEqualTo(before.links());
    }

    @Test
    void keepsIndependentSegmentsWhenDeletingAFormerLaneAnchor() {
        Long root = service.addNode(ROUTE_ID, planned(null, null));
        Long first = service.addNode(ROUTE_ID, planned(root, "BEFORE"));
        Long existing = service.addNode(ROUTE_ID, planned(root, "AFTER"));
        Long bridge = edge(service.getRouteGraph(ROUTE_ID), first, root).linkId();

        service.deleteLink(ROUTE_ID, bridge);
        UpgradeRouteGraphDTO disconnected = service.getRouteGraph(ROUTE_ID);
        assertThat(node(disconnected, first).laneId()).isNotEqualTo(node(disconnected, root).laneId());
        assertThat(node(disconnected, root).laneId()).isEqualTo(node(disconnected, existing).laneId());

        Long newSuccessor = service.addNode(ROUTE_ID, planned(first, "AFTER"));
        UpgradeRouteGraphDTO graph = service.getRouteGraph(ROUTE_ID);
        assertThat(node(graph, newSuccessor).laneId()).isEqualTo(node(graph, first).laneId());
        assertThat(graph.links()).hasSize(2);
    }

    @Test
    void disconnectsOnlyRemovedNodeWhenTheRouteBranches() {
        Long first = service.addNode(ROUTE_ID, planned(null, null));
        Long removed = service.addNode(ROUTE_ID, planned(first, "AFTER"));
        Long next = service.addNode(ROUTE_ID, planned(removed, "AFTER"));
        Long tail = service.addNode(ROUTE_ID, planned(next, "AFTER"));
        EquipUpgradeNodeRequest branchRequest = planned(removed, "BEFORE");
        branchRequest.setBeforeMode("BRANCH");
        Long branch = service.addNode(ROUTE_ID, branchRequest);
        UpgradeRouteGraphDTO before = service.getRouteGraph(ROUTE_ID);
        Long untouched = edge(before, next, tail).linkId();

        assertThatThrownBy(() -> service.deleteNode(ROUTE_ID, removed, true)).isInstanceOf(BizException.class);
        service.deleteNode(ROUTE_ID, removed, false);
        UpgradeRouteGraphDTO after = service.getRouteGraph(ROUTE_ID);
        assertThat(after.nodes()).extracting(UpgradeGraphNodeDTO::nodeId).containsExactlyInAnyOrder(first, next, tail, branch);
        assertThat(after.links()).extracting(UpgradeGraphLinkDTO::linkId).containsExactly(untouched);
    }

    @Test
    void preventsAddingTheSameWishlistTwice() {
        Long first = service.addNode(ROUTE_ID, planned(null, null));
        WishlistItem item = new WishlistItem();
        item.setId(900L);
        item.setName("计划设备");
        item.setExpectedPrice(new BigDecimal("200.00"));
        when(wishlist.findByIdForUpdate(900L)).thenReturn(item);
        when(wishlist.findById(900L)).thenReturn(item);
        EquipUpgradeNodeRequest request = new EquipUpgradeNodeRequest();
        request.setNodeType("WISHLIST");
        request.setWishlistId(900L);
        request.setAnchorNodeId(first);
        request.setPosition("AFTER");
        Long wishNode = service.addNode(ROUTE_ID, request);

        request.setPosition("ALTERNATIVE");
        assertThatThrownBy(() -> service.addNode(ROUTE_ID, request)).isInstanceOf(BizException.class);
        UpgradeRouteGraphDTO graph = service.getRouteGraph(ROUTE_ID);
        assertThat(graph.nodes()).hasSize(2);
        assertThat(node(graph, wishNode).wishlistId()).isEqualTo(900L);
        assertThat(graph.planSummary().plannedBudget()).isEqualByComparingTo("200.00");
    }

    @Test
    void createsRouteWithBothPurchasedGenerationsAndKeepsThemInOneLane() {
        DeviceAsset current = asset(2L);
        DeviceAsset previous = asset(1L);
        current.setCategoryId(4L);
        previous.setCategoryId(4L);
        current.setPredecessorAssetId(1L);
        when(assets.findById(2L)).thenReturn(current);
        when(assets.findById(1L)).thenReturn(previous);
        when(routes.insert(any())).thenAnswer(call -> {
            EquipUpgradeRoute route = call.getArgument(0);
            route.setId(ROUTE_ID);
            return 1;
        });
        EquipUpgradeRouteRequest request = new EquipUpgradeRouteRequest();
        request.setRootAssetId(2L);
        request.setName("设备升级");
        service.createRoute(request);

        assertThat(savedNodes.values()).extracting(EquipUpgradeNode::getAssetId).containsExactly(2L, 1L);
        assertThat(savedNodes.values()).extracting(EquipUpgradeNode::getLaneId).containsOnly(101L);
        assertThat(savedLinks.values()).singleElement().satisfies(link -> {
            assertThat(link.getFromNodeId()).isEqualTo(102L);
            assertThat(link.getToNodeId()).isEqualTo(101L);
        });
    }

    @Test
    void itemEditReplacesOnlyItsOlderGenerationAndRejectsAmbiguousRoutes() {
        seedLegacyNode(1L, 1, 0, true);
        seedLegacyNode(2L, 2, 0, true);
        seedLegacyNode(3L, 3, 0, true);
        seedLink(21L, 1L, 2L, "SEQUENCE");
        seedLink(22L, 2L, 3L, "SEQUENCE");
        DeviceAsset current = asset(2L);
        current.setCategoryId(4L);
        DeviceAsset replacement = asset(4L);
        replacement.setCategoryId(4L);
        when(assets.findById(2L)).thenReturn(current);
        when(assets.findById(4L)).thenReturn(replacement);
        when(nodes.findAssetUpgradeMemberships(2L)).thenReturn(List.of(new AssetUpgradeMembership(ROUTE_ID, 2L, 1L)));
        service.updateAssetPredecessor(2L, 4L);
        assertThat(savedLinks).containsKey(22L).doesNotContainKey(21L);
        assertThat(savedLinks.values()).anySatisfy(link -> {
            assertThat(link.getFromNodeId()).isEqualTo(101L);
            assertThat(link.getToNodeId()).isEqualTo(2L);
        });
        when(nodes.findAssetUpgradeMemberships(2L)).thenReturn(List.of(
                new AssetUpgradeMembership(ROUTE_ID, 2L, 4L), new AssetUpgradeMembership(2L, 42L, 1L)));
        assertThat(service.getAssetUpgradeContext(2L).ambiguous()).isTrue();
        assertThatThrownBy(() -> service.updateAssetPredecessor(2L, null)).isInstanceOf(BizException.class);
        assertThat(savedLinks).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void addingMissingPredecessorFromAssetDetailKeepsBothParallelColumnsInPlace(boolean alreadyInRoute) {
        seedLegacyNode(1L, 2, 0, true);
        seedLegacyNode(2L, 2, 1, false);
        seedLegacyNode(3L, 1, 1, false);
        seedLink(21L, 1L, 2L, "PARALLEL");
        seedLink(22L, 3L, 2L, "SEQUENCE");
        if (alreadyInRoute) {
            seedLegacyNode(4L, 1, 2, false);
        }
        DeviceAsset current = asset(1L);
        current.setCategoryId(4L);
        DeviceAsset predecessor = asset(4L);
        predecessor.setCategoryId(4L);
        when(assets.findById(1L)).thenReturn(current);
        when(assets.findById(4L)).thenReturn(predecessor);
        when(nodes.findAssetUpgradeMemberships(1L)).thenReturn(List.of(new AssetUpgradeMembership(ROUTE_ID, 1L, null)));

        UpgradeRouteGraphDTO before = service.getRouteGraph(ROUTE_ID);
        service.updateAssetPredecessor(1L, 4L);
        UpgradeRouteGraphDTO after = service.getRouteGraph(ROUTE_ID);

        assertThat(node(after, 1L)).isEqualTo(node(before, 1L));
        assertThat(node(after, 2L)).isEqualTo(node(before, 2L));
        assertThat(node(after, 3L)).isEqualTo(node(before, 3L));
        Long predecessorNodeId = alreadyInRoute ? 4L : 101L;
        assertThat(node(after, predecessorNodeId).laneId()).isEqualTo(node(before, 1L).laneId());
        assertThat(edge(after, predecessorNodeId, 1L).relationType()).isEqualTo("SEQUENCE");
        assertThat(edge(after, 3L, 2L)).isEqualTo(edge(before, 3L, 2L));
        assertThat(edge(after, 1L, 2L)).isEqualTo(edge(before, 1L, 2L));
    }

    private EquipUpgradeNodeRequest planned(Long anchor, String position) {
        EquipUpgradeNodeRequest request = new EquipUpgradeNodeRequest();
        request.setNodeType("PLANNED");
        request.setTargetName("计划节点");
        request.setAnchorNodeId(anchor);
        request.setPosition(position);
        return request;
    }

    private EquipUpgradeLinkRequest link(Long from, Long to, String type) {
        EquipUpgradeLinkRequest request = new EquipUpgradeLinkRequest();
        request.setFromNodeId(from);
        request.setToNodeId(to);
        request.setRelationType(type);
        return request;
    }

    private UpgradeGraphNodeDTO node(UpgradeRouteGraphDTO graph, Long id) {
        return graph.nodes().stream().filter(node -> id.equals(node.nodeId())).findFirst().orElseThrow();
    }

    private UpgradeGraphLinkDTO edge(UpgradeRouteGraphDTO graph, Long from, Long to) {
        return graph.links().stream().filter(link -> from.equals(link.fromNodeId()) && to.equals(link.toNodeId()))
                .findFirst().orElseThrow();
    }

    private void seedLegacyNode(Long id, int level, int sort, boolean mainline) {
        EquipUpgradeNode node = new EquipUpgradeNode();
        node.setId(id);
        node.setRouteId(ROUTE_ID);
        node.setAssetId(id);
        node.setNodeType("ASSET");
        node.setLevel(level);
        node.setSort(sort);
        node.setMainline(mainline);
        node.setStatus("PLANNED");
        savedNodes.put(id, node);
    }

    private void seedLink(Long id, Long from, Long to, String type) {
        EquipUpgradeLink link = new EquipUpgradeLink();
        link.setId(id);
        link.setRouteId(ROUTE_ID);
        link.setFromNodeId(from);
        link.setToNodeId(to);
        link.setRelationType(type);
        savedLinks.put(id, link);
    }

    private DeviceAsset asset(Long id) {
        DeviceAsset asset = new DeviceAsset();
        asset.setId(id);
        asset.setName("设备 " + id);
        asset.setStatus("使用中");
        return asset;
    }

    private void purchase(Long id, String amount, LocalDate date) {
        Purchase purchase = new Purchase();
        purchase.setType("PRIMARY");
        purchase.setPrice(new BigDecimal(amount));
        purchase.setPurchaseDate(date);
        when(purchases.findByAssetId(id)).thenReturn(List.of(purchase));
    }

    private void sale(Long id, String income) {
        Sale sale = new Sale();
        sale.setSaleScope("ASSET");
        sale.setSalePrice(new BigDecimal(income));
        sale.setNetIncome(new BigDecimal(income));
        sale.setSaleDate(LocalDate.of(2025, 3, 15));
        when(sales.findByAssetId(id)).thenReturn(List.of(sale));
    }

    private EquipUpgradeNode copyNode(EquipUpgradeNode node) {
        EquipUpgradeNode copy = new EquipUpgradeNode();
        BeanUtils.copyProperties(node, copy);
        return copy;
    }

    private EquipUpgradeLink copyLink(EquipUpgradeLink link) {
        EquipUpgradeLink copy = new EquipUpgradeLink();
        BeanUtils.copyProperties(link, copy);
        return copy;
    }
}
