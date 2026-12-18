package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.EquipUpgradeLinkMapper;
import com.digiledger.backend.mapper.EquipUpgradeNodeMapper;
import com.digiledger.backend.mapper.EquipUpgradeRouteMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeContext;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeMembership;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeLinkRequest;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeNodeRequest;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeRouteDTO;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeRouteRequest;
import com.digiledger.backend.model.dto.upgrade.UpgradeActualSummaryDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradeGraphLinkDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradeGraphNodeDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradePlanSummaryDTO;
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
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.util.StoragePathHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.digiledger.backend.service.impl.UpgradeRouteTopology.ALTERNATIVE;
import static com.digiledger.backend.service.impl.UpgradeRouteTopology.SEQUENCE;
import static com.digiledger.backend.service.impl.UpgradeRouteTopology.invalid;
import static com.digiledger.backend.service.impl.UpgradeRouteTopology.isHorizontal;

/**
 * 升级路线领域服务。
 * <p>本服务只引用物品、购买和出售的实时数据，不复制交易数据；因此物品明细修正后，
 * 路线图、关系差额和总收支会在下次读取时同步刷新。</p>
 */
@Service
public class EquipUpgradeServiceImpl implements EquipUpgradeService {

    private static final String ROUTE_ARCHIVED = "ARCHIVED";
    private static final String NODE_ASSET = "ASSET";
    private static final String NODE_PLANNED = "PLANNED";
    private static final String NODE_WISHLIST = "WISHLIST";
    private static final String SALE_SCOPE_ASSET = "ASSET";

    private final EquipUpgradeRouteMapper routeMapper;
    private final EquipUpgradeNodeMapper nodeMapper;
    private final EquipUpgradeLinkMapper linkMapper;
    private final AssetMapper assetMapper;
    private final PurchaseMapper purchaseMapper;
    private final SaleMapper saleMapper;
    private final WishlistMapper wishlistMapper;
    private final StoragePathHelper storagePathHelper;

    public EquipUpgradeServiceImpl(EquipUpgradeRouteMapper routeMapper,
                                   EquipUpgradeNodeMapper nodeMapper,
                                   EquipUpgradeLinkMapper linkMapper,
                                   AssetMapper assetMapper,
                                   PurchaseMapper purchaseMapper,
                                   SaleMapper saleMapper,
                                   WishlistMapper wishlistMapper,
                                   StoragePathHelper storagePathHelper) {
        this.routeMapper = routeMapper;
        this.nodeMapper = nodeMapper;
        this.linkMapper = linkMapper;
        this.assetMapper = assetMapper;
        this.purchaseMapper = purchaseMapper;
        this.saleMapper = saleMapper;
        this.wishlistMapper = wishlistMapper;
        this.storagePathHelper = storagePathHelper;
    }

    /** 查询所有未删除路线，并附带真实与计划口径的独立汇总。 */
    @Override
    public List<EquipUpgradeRouteDTO> listRoutes() {
        return routeMapper.findAll().stream().map(this::toRouteDTO).toList();
    }

    /**
     * 创建路线；传入 firstNode 时路线和首节点在同一事务中落库，避免产生空路线。
     * 旧客户端仍可不传 firstNode 创建路线，以保持已经发布接口的兼容性。
     */
    @Override
    @Transactional
    public Long createRoute(EquipUpgradeRouteRequest request) {
        assetMapper.lockUpgradeRelationships();
        EquipUpgradeNodeRequest firstNode = request.getFirstNode();
        if (firstNode != null) {
            lockSelectedWishlist(firstNode);
        }
        Long rootAssetId = request.getRootAssetId();
        if (firstNode != null && NODE_ASSET.equals(resolveNodeType(firstNode)) && firstNode.getAssetId() != null) {
            if (rootAssetId != null && !Objects.equals(rootAssetId, firstNode.getAssetId())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "起点物品与首节点物品必须一致");
            }
            rootAssetId = firstNode.getAssetId();
        }
        DeviceAsset rootAsset = rootAssetId == null ? null : requireAsset(rootAssetId);
        if (rootAsset != null && firstNode == null) {
            firstNode = new EquipUpgradeNodeRequest();
            firstNode.setAssetId(rootAssetId);
        }
        DeviceAsset previous = rootAsset != null && NODE_ASSET.equals(resolveNodeType(firstNode))
                ? routeSeedPredecessor(rootAsset) : null;

        EquipUpgradeRoute route = new EquipUpgradeRoute();
        route.setName(request.getName());
        route.setRootAssetId(rootAssetId);
        route.setRemark(request.getRemark());
        route.setMainAssetId(request.getMainAssetId());
        route.setPlanYear(request.getPlanYear());
        route.setAnnualBudget(request.getAnnualBudget());
        route.setRouteType(defaultValue(request.getRouteType(), "ACTUAL"));
        route.setStatus(defaultValue(request.getStatus(), "ACTIVE"));
        route.setIsDeleted(0);
        routeMapper.insert(route);

        if (firstNode != null) {
            EquipUpgradeNode node = new EquipUpgradeNode();
            node.setRouteId(route.getId());
            applyNodeRequest(node, firstNode);
            node.setLevel(1);
            node.setSort(0);
            node.setIsDeleted(0);
            nodeMapper.insert(node);
            if (previous == null) {
                node.setLaneId(node.getId());
                node.setLaneOrder(0);
                nodeMapper.updateLayout(node);
            } else {
                UpgradeRouteTopology topology = new UpgradeRouteTopology(List.of(node), List.of());
                topology.layout(false);
                EquipUpgradeNode predecessor = addActualNode(topology, route.getId(), previous.getId(), node);
                topology.assignLane(List.of(predecessor), node);
                topology.addLink(predecessor.getId(), node.getId(), SEQUENCE, null);
                saveTopology(topology, true);
            }
        }
        return route.getId();
    }

    /** 修改路线基础信息；归档路线必须先恢复为 ACTIVE 才能编辑。 */
    @Override
    @Transactional
    public void updateRoute(Long id, EquipUpgradeRouteRequest request) {
        EquipUpgradeRoute route = lockRoute(id);
        if (request.getRootAssetId() != null) {
            requireAsset(request.getRootAssetId());
        }
        if (request.getMainAssetId() != null) {
            requireAssetInRoute(id, request.getMainAssetId());
        }
        route.setName(request.getName());
        // 编辑路线时前端通常只提交变更字段，未提交的主物品/起点必须保留。
        if (request.getRootAssetId() != null) {
            route.setRootAssetId(request.getRootAssetId());
        }
        if (request.getMainAssetId() != null) {
            route.setMainAssetId(request.getMainAssetId());
        }
        route.setRemark(request.getRemark());
        route.setPlanYear(request.getPlanYear());
        route.setAnnualBudget(request.getAnnualBudget());
        route.setRouteType(defaultValue(request.getRouteType(), route.getRouteType()));
        route.setStatus(defaultValue(request.getStatus(), route.getStatus()));
        routeMapper.update(route);
    }

    @Override
    @Transactional
    public void deleteRoute(Long id) {
        lockRoute(id);
        linkMapper.softDeleteByRoute(id);
        nodeMapper.softDeleteByRoute(id);
        routeMapper.softDelete(id);
    }

    /** 在锚点的列添加前后代，或为同级设备建立新列。 */
    @Override
    @Transactional
    public Long addNode(Long routeId, EquipUpgradeNodeRequest request) {
        assetMapper.lockUpgradeRelationships();
        lockSelectedWishlist(request);
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeNode anchor = request.getAnchorNodeId() == null ? null : topology.node(request.getAnchorNodeId());
        String position = request.getPosition();
        boolean horizontal = "ALTERNATIVE".equals(position);
        boolean before = anchor != null && "BEFORE".equals(position);
        boolean branch = before && "BRANCH".equals(request.getBeforeMode());
        if (anchor != null && !horizontal && !before && !"AFTER".equals(position)) {
            throw invalid("基于已有设备添加时必须选择前代、同级或下一代");
        }
        if (request.getRelationType() != null && (anchor == null || !horizontal)) {
            throw invalid("仅添加同级设备时可以选择横向关系类型");
        }
        if (request.getInsertLinkId() != null && (anchor == null || horizontal || branch)) {
            throw invalid("仅插入前后代时可以指定要替换的关系");
        }

        EquipUpgradeLink replaced = null;
        if (anchor != null && !horizontal && !branch) {
            List<EquipUpgradeLink> candidates = before ? topology.incoming(anchor.getId()) : topology.outgoing(anchor.getId());
            List<EquipUpgradeLink> sameLane = candidates.stream().filter(link ->
                    topology.sameLane(link.getFromNodeId(), link.getToNodeId())).toList();
            List<EquipUpgradeLink> eligible = request.getInsertLinkId() == null ? sameLane : candidates;
            replaced = chooseLink(eligible, request.getInsertLinkId(), "请明确选择需要插入的升级关系");
            if (replaced == null && (!candidates.isEmpty() || "INSERT".equals(request.getBeforeMode()))) {
                throw invalid("请选择要替换的升级关系后再插入一代");
            }
        }

        EquipUpgradeNode node = new EquipUpgradeNode();
        node.setRouteId(routeId);
        node.setIsDeleted(0);
        applyNodeRequest(node, request);
        ensureReferenceIsUnique(topology.nodes(), node);
        int level = anchor == null ? Objects.requireNonNullElse(request.getLevel(), 1) : anchor.getLevel();
        node.setLevel(before ? Math.max(1, level - 1) : level);
        node.setSort(Objects.requireNonNullElse(request.getSort(), 0));
        nodeMapper.insert(node);
        topology.addNode(node, horizontal || branch ? null : anchor);
        if (replaced != null) {
            topology.removeLink(replaced);
            topology.addLink(replaced.getFromNodeId(), node.getId(), SEQUENCE, null);
            topology.addLink(node.getId(), replaced.getToNodeId(), SEQUENCE, null);
        } else if (anchor != null && before) {
            topology.addLink(node.getId(), anchor.getId(), SEQUENCE, null);
        } else if (anchor != null) {
            String type = horizontal ? defaultValue(request.getRelationType(), ALTERNATIVE) : SEQUENCE;
            topology.addLink(anchor.getId(), node.getId(), type, null);
        }
        saveTopology(topology, true);
        return node.getId();
    }

    /** 更新节点信息及旧版主物品字段，保留原有连接和位置。 */
    @Override
    @Transactional
    public void updateNode(Long routeId, Long nodeId, EquipUpgradeNodeRequest request) {
        assetMapper.lockUpgradeRelationships();
        lockSelectedWishlist(request);
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeNode node = topology.node(nodeId);
        applyNodeRequest(node, request);
        ensureReferenceIsUnique(topology.nodes(), node);
        nodeMapper.update(node);
        saveTopology(topology, false);
    }

    private void applyNodeRequest(EquipUpgradeNode node, EquipUpgradeNodeRequest request) {
        String nodeType = resolveNodeType(request);
        if (NODE_ASSET.equals(nodeType)) {
            if (request.getAssetId() == null) {
                throw invalid("真实物品节点必须选择已有物品");
            }
            requireAsset(request.getAssetId());
        } else if (NODE_PLANNED.equals(nodeType) && !StringUtils.hasText(request.getTargetName())) {
            throw invalid("旧计划节点必须填写目标物品名称");
        }
        node.setAssetId(NODE_ASSET.equals(nodeType) ? request.getAssetId() : null);
        node.setWishlistId(NODE_WISHLIST.equals(nodeType) ? request.getWishlistId() : null);
        node.setNodeType(nodeType);
        if (request.getMainline() != null) {
            node.setMainline(request.getMainline());
        } else if (node.getMainline() == null) {
            node.setMainline(!"ALTERNATIVE".equals(request.getPosition()));
        }
        node.setLabel(request.getLabel());
        node.setAlternativePurpose(request.getAlternativePurpose());
        node.setRemark(request.getRemark());
        node.setTitle(request.getTitle());
        node.setTargetName(request.getTargetName());
        node.setPeriodLabel(request.getPeriodLabel());
        node.setPlannedBudget(request.getPlannedBudget());
        node.setExpectedRecovery(request.getExpectedRecovery());
        node.setStatus(defaultValue(request.getStatus(), NODE_WISHLIST.equals(nodeType) ? "READY" : "PLANNED"));
    }

    /** 删除节点及关联边。可选重连唯一的前代和后继。 */
    @Override
    @Transactional
    public void deleteNode(Long routeId, Long nodeId, boolean reconnect) {
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeNode node = topology.node(nodeId);
        List<EquipUpgradeLink> predecessors = topology.incoming(nodeId);
        List<EquipUpgradeLink> successors = topology.outgoing(nodeId);
        if (reconnect && (predecessors.size() != 1 || successors.size() != 1)) {
            throw invalid("只有具备唯一直接前代和后继的节点可以重连");
        }
        if (!reconnect && predecessors.stream().anyMatch(link ->
                topology.sameLane(link.getFromNodeId(), nodeId))) {
            for (EquipUpgradeLink successor : successors) {
                splitLaneAfter(topology, successor);
            }
        }
        topology.removeNode(node);
        if (reconnect) {
            Long from = predecessors.get(0).getFromNodeId();
            Long to = successors.get(0).getToNodeId();
            if (!topology.hasSequence(from, to)) {
                topology.addLink(from, to, SEQUENCE, null);
            }
        }
        saveTopology(topology, reconnect);
        nodeMapper.softDelete(nodeId);
    }

    /** 改接已有节点及其同列后继，必要时插入目标前代已有的后续升级路径。 */
    @Override
    @Transactional
    public void changePredecessor(Long routeId, Long nodeId, UpgradePredecessorRequest request) {
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeNode node = topology.node(nodeId);
        EquipUpgradeNode predecessor = topology.node(request.predecessorNodeId());
        List<EquipUpgradeNode> moved = topology.sameLaneSuffix(node);
        if (moved.contains(predecessor)) {
            throw invalid("不能将设备改接到自身或同列后继");
        }

        EquipUpgradeLink old = chooseLink(topology.incoming(nodeId), request.predecessorLinkId(), "请明确选择要更换的原前代关系");
        boolean alreadyLinked = topology.hasSequence(predecessor.getId(), nodeId);
        if (alreadyLinked && old != null && !predecessor.getId().equals(old.getFromNodeId())) {
            topology.removeLink(old);
        }
        if (alreadyLinked && !request.insert() && request.successorLinkId() == null
                && topology.sameLane(predecessor.getId(), nodeId)) {
            saveTopology(topology, false);
            return;
        }
        List<EquipUpgradeLink> successors = topology.outgoing(predecessor.getId()).stream()
                .filter(link -> !nodeId.equals(link.getToNodeId())).toList();
        List<EquipUpgradeLink> sameLane = successors.stream()
                .filter(link -> topology.sameLane(predecessor.getId(), link.getToNodeId())).toList();
        List<EquipUpgradeLink> eligible = !sameLane.isEmpty() && request.successorLinkId() == null ? sameLane : successors;
        EquipUpgradeLink successor = chooseLink(eligible, request.successorLinkId(), "请明确选择目标前代要插入的关系");
        if (request.insert() != (successor != null)) {
            throw invalid(successor == null ? "目标前代已无选定的后继，请刷新后重试" : "目标前代已有后继，请确认插入一代");
        }
        if (!alreadyLinked && old != null) {
            topology.removeLink(old);
        }
        if (successor != null) {
            EquipUpgradeNode tail = topology.tail(moved);
            topology.removeLink(successor);
            topology.addLink(tail.getId(), successor.getToNodeId(), SEQUENCE, null);
        }
        if (!alreadyLinked) {
            topology.addLink(predecessor.getId(), nodeId, SEQUENCE, null);
        }
        topology.assignLane(moved, predecessor);
        moved.forEach(member -> member.setLevel(1));
        saveTopology(topology, true);
    }

    /** 新增显式关系并验证前后代与同级约束可以同时满足。 */
    @Override
    @Transactional
    public Long addLink(Long routeId, EquipUpgradeLinkRequest request) {
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeNode from = topology.node(request.getFromNodeId());
        EquipUpgradeNode to = topology.node(request.getToNodeId());
        String type = defaultValue(request.getRelationType(), SEQUENCE);
        if (!SEQUENCE.equals(type) && !isHorizontal(type)) {
            throw invalid("关系类型仅支持 SEQUENCE、PARALLEL 或 ALTERNATIVE");
        }
        if (SEQUENCE.equals(type) && !topology.sameLane(from.getId(), to.getId())
                && topology.outgoing(from.getId()).stream().noneMatch(link -> topology.sameLane(from.getId(), link.getToNodeId()))
                && topology.incoming(to.getId()).stream().noneMatch(link -> topology.sameLane(link.getFromNodeId(), to.getId()))) {
            topology.assignLane(topology.sameLaneSuffix(to), from);
        }
        EquipUpgradeLink created = topology.addLink(from.getId(), to.getId(), type, request.getRemark());
        saveTopology(topology, true);
        return created.getId();
    }

    /** 原地变更横向关系类型及保留其 ID。 */
    @Override
    @Transactional
    public void changeRelationType(Long routeId, Long linkId, UpgradeRelationTypeRequest request) {
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeLink link = topology.link(linkId);
        if (!isHorizontal(link.getRelationType()) || !isHorizontal(request.relationType())) {
            throw invalid("仅能在并行关系与备用关系之间切换");
        }
        if (!request.relationType().equals(link.getRelationType())) {
            linkMapper.updateRelationType(routeId, linkId, request.relationType());
        }
    }

    /** 删除指定关系并保留其余连线。 */
    @Override
    @Transactional
    public void deleteLink(Long routeId, Long linkId) {
        requireEditableRoute(routeId);
        UpgradeRouteTopology topology = loadTopology(routeId);
        EquipUpgradeLink link = topology.link(linkId);
        if (UpgradeRouteTopology.isSequence(link) && topology.hasNode(link.getFromNodeId())
                && topology.hasNode(link.getToNodeId())) {
            splitLaneAfter(topology, link);
        }
        topology.removeLink(link);
        saveTopology(topology, false);
    }

    private void splitLaneAfter(UpgradeRouteTopology topology, EquipUpgradeLink link) {
        if (topology.sameLane(link.getFromNodeId(), link.getToNodeId())) {
            EquipUpgradeNode start = topology.node(link.getToNodeId());
            topology.assignNewLane(topology.sameLaneSuffix(start), start.getId());
        }
    }

    @Override
    public AssetUpgradeContext getAssetUpgradeContext(Long assetId) {
        return assetUpgradeContext(nodeMapper.findAssetUpgradeMemberships(assetId));
    }

    private AssetUpgradeContext assetUpgradeContext(List<AssetUpgradeMembership> memberships) {
        if (memberships.isEmpty()) return AssetUpgradeContext.STANDALONE;
        List<Long> routeIds = memberships.stream().map(AssetUpgradeMembership::routeId).distinct().toList();
        // 每条路线都应给出同一个答案（包括没有前代），跨路线之间不猜测。
        List<Long> predecessors = memberships.stream().map(AssetUpgradeMembership::predecessorAssetId)
                .distinct().toList();
        long nodeCount = memberships.stream().map(AssetUpgradeMembership::nodeId).distinct().count();
        boolean ambiguous = predecessors.size() > 1 || nodeCount > routeIds.size() || memberships.size() > nodeCount;
        return new AssetUpgradeContext(routeIds, ambiguous ? null : predecessors.get(0), ambiguous,
                !ambiguous && routeIds.size() == 1);
    }

    private DeviceAsset routeSeedPredecessor(DeviceAsset asset) {
        AssetUpgradeContext context = getAssetUpgradeContext(asset.getId());
        Long previousId = context.managedByRoute() ? context.predecessorAssetId() : asset.getPredecessorAssetId();
        DeviceAsset previous = previousId == null ? null : assetMapper.findById(previousId);
        return previous != null && !Objects.equals(previous.getId(), asset.getId())
                && Objects.equals(previous.getCategoryId(), asset.getCategoryId()) ? previous : null;
    }

    @Override
    @Transactional
    public void updateAssetPredecessor(Long assetId, Long predecessorId) {
        assetMapper.lockUpgradeRelationships();
        List<AssetUpgradeMembership> memberships = nodeMapper.findAssetUpgradeMemberships(assetId);
        AssetUpgradeContext context = assetUpgradeContext(memberships);
        if (!context.managedByRoute() || !context.editable()) {
            throw invalid("该物品的前代涉及多条关系或路线，请在升级路线中调整");
        }
        if (Objects.equals(context.predecessorAssetId(), predecessorId)) return;

        AssetUpgradeMembership membership = memberships.get(0);
        requireEditableRoute(membership.routeId());
        UpgradeRouteTopology topology = loadTopology(membership.routeId());
        EquipUpgradeNode node = topology.node(membership.nodeId());
        List<EquipUpgradeLink> oldLinks = topology.incoming(node.getId()).stream()
                .filter(link -> Objects.equals(topology.node(link.getFromNodeId()).getAssetId(), context.predecessorAssetId())
                        && context.predecessorAssetId() != null).toList();
        for (EquipUpgradeLink old : oldLinks) {
            splitLaneAfter(topology, old);
            topology.removeLink(old);
        }
        if (predecessorId != null) {
            DeviceAsset current = requireAsset(assetId);
            DeviceAsset previous = requireAsset(predecessorId);
            if (Objects.equals(assetId, predecessorId) || !Objects.equals(current.getCategoryId(), previous.getCategoryId())) {
                throw invalid("上代产品必须是另一件同类别物品");
            }
            List<EquipUpgradeNode> existing = topology.nodes().stream()
                    .filter(candidate -> Objects.equals(candidate.getAssetId(), predecessorId)).toList();
            if (existing.size() > 1) {
                throw invalid("路线中存在重复物品，请在路线中调整");
            }
            EquipUpgradeNode predecessor = existing.isEmpty()
                    ? addActualNode(topology, membership.routeId(), predecessorId, node) : existing.get(0);
            boolean freeOutgoing = topology.outgoing(predecessor.getId()).stream()
                    .noneMatch(link -> topology.sameLane(link.getFromNodeId(), link.getToNodeId()));
            boolean freeIncoming = topology.incoming(node.getId()).stream()
                    .noneMatch(link -> topology.sameLane(link.getFromNodeId(), link.getToNodeId()));
            if (freeIncoming && isStandaloneLaneNode(topology, predecessor)) {
                // 补录的独立前代并入当前物品列，保留两条并行链的列位置。
                topology.assignLane(List.of(predecessor), node);
            } else if (freeOutgoing && freeIncoming && context.predecessorAssetId() != null) {
                topology.assignLane(topology.sameLaneSuffix(node), predecessor);
            }
            topology.addLink(predecessor.getId(), node.getId(), SEQUENCE, null);
        }
        saveTopology(topology, true);
    }

    private boolean isStandaloneLaneNode(UpgradeRouteTopology topology, EquipUpgradeNode node) {
        Long nodeId = node.getId();
        return topology.links().stream().noneMatch(link ->
                nodeId.equals(link.getFromNodeId()) || nodeId.equals(link.getToNodeId()))
                && topology.nodes().stream().noneMatch(other ->
                !nodeId.equals(other.getId()) && topology.sameLane(nodeId, other.getId()));
    }

    private EquipUpgradeNode addActualNode(UpgradeRouteTopology topology, Long routeId, Long assetId,
                                           EquipUpgradeNode anchor) {
        EquipUpgradeNodeRequest request = new EquipUpgradeNodeRequest();
        request.setAssetId(assetId);
        EquipUpgradeNode node = new EquipUpgradeNode();
        node.setRouteId(routeId);
        node.setIsDeleted(0);
        applyNodeRequest(node, request);
        node.setLevel(Math.max(1, anchor.getLevel() - 1));
        node.setSort(0);
        nodeMapper.insert(node);
        topology.addNode(node, null);
        return node;
    }

    private EquipUpgradeLink chooseLink(List<EquipUpgradeLink> candidates, Long expectedId, String ambiguousMessage) {
        if (expectedId != null) {
            return candidates.stream().filter(link -> expectedId.equals(link.getId())).findFirst()
                    .orElseThrow(() -> invalid("所选升级关系已变更，请刷新路线并重新预览"));
        }
        if (candidates.size() > 1) {
            throw invalid(ambiguousMessage);
        }
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private UpgradeRouteTopology loadTopology(Long routeId) {
        UpgradeRouteTopology topology = new UpgradeRouteTopology(nodeMapper.findByRouteId(routeId), linkMapper.findByRouteId(routeId));
        topology.layout(false);
        return topology;
    }

    private void saveTopology(UpgradeRouteTopology topology, boolean strict) {
        topology.layout(strict);
        topology.deletedLinks().forEach(linkMapper::softDelete);
        topology.addedLinks().forEach(linkMapper::insert);
        topology.updatedNodes().forEach(nodeMapper::updateLayout);
    }

    /** 读取路线图并按需求文档输出节点、关系计算、真实汇总、计划汇总和数据告警。 */
    @Override
    @Transactional(readOnly = true)
    public UpgradeRouteGraphDTO getRouteGraph(Long routeId) {
        EquipUpgradeRoute route = requireRoute(routeId);
        UpgradeRouteTopology topology = new UpgradeRouteTopology(nodeMapper.findByRouteId(routeId), linkMapper.findByRouteId(routeId));
        List<String> layoutWarnings = topology.layout(false);
        List<EquipUpgradeNode> nodes = topology.nodes();
        List<EquipUpgradeLink> links = topology.links();
        Map<Long, DeviceAsset> assets = loadAssets(nodes.stream().map(EquipUpgradeNode::getAssetId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, WishlistItem> wishlists = loadWishlists(nodes);
        Map<Long, AssetFinancials> financials = buildFinancials(assets.keySet());
        Map<Long, EquipUpgradeNode> nodeMap = nodes.stream()
                .collect(Collectors.toMap(EquipUpgradeNode::getId, item -> item));

        List<UpgradeGraphNodeDTO> nodeDTOs = nodes.stream()
                .map(node -> toNodeDTO(node, assets.get(node.getAssetId()), financials.get(node.getAssetId()), wishlists.get(node.getWishlistId())))
                .toList();
        List<UpgradeGraphLinkDTO> linkDTOs = links.stream()
                .map(link -> toLinkDTO(link, nodeMap, assets, financials))
                .toList();
        UpgradeActualSummaryDTO actualSummary = buildActualSummary(nodes, financials);
        UpgradePlanSummaryDTO planSummary = buildPlanSummary(nodes, wishlists);
        List<String> warnings = new ArrayList<>(layoutWarnings);
        if (nodes.stream().map(EquipUpgradeNode::getAssetId).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(id -> id, Collectors.counting())).values().stream().anyMatch(count -> count > 1)) {
            warnings.add("路线中存在重复关联的历史物品，请检查对应节点");
        }
        nodeDTOs.stream().flatMap(node -> node.dataWarnings().stream()).distinct().forEach(warnings::add);
        return new UpgradeRouteGraphDTO(route.getId(), route.getName(), route.getRemark(), route.getPlanYear(),
                route.getAnnualBudget(), nodeDTOs, linkDTOs, toRouteDTO(route, nodes, planSummary), actualSummary, planSummary, warnings);
    }

    private UpgradeGraphNodeDTO toNodeDTO(EquipUpgradeNode node, DeviceAsset asset, AssetFinancials financials, WishlistItem wishlist) {
        String nodeType = defaultValue(node.getNodeType(), node.getAssetId() == null ? NODE_PLANNED : NODE_ASSET);
        List<String> warnings = new ArrayList<>();
        if (NODE_WISHLIST.equals(nodeType) && wishlist != null) {
            return new UpgradeGraphNodeDTO(node.getId(), null, wishlist.getName(), null, zero(), zero(), false,
                    null, storagePathHelper.toBrowserUrl(wishlist.getImageUrl()), node.getLevel(), node.getSort(), node.getLabel(), node.getRemark(),
                    null, wishlist.getName(), null, wishlist.getExpectedPrice(), null, wishlist.getStatus(), nodeType,
                    wishlist.getBrandId() == null ? null : "心愿物品", wishlist.getModel(), null, null, null, null, null, null, List.of(),
                    node.getAlternativePurpose(), node.getWishlistId(), Boolean.TRUE.equals(node.getMainline()), node.getLaneId(), node.getLaneOrder());
        }
        if (NODE_PLANNED.equals(nodeType)) {
            return new UpgradeGraphNodeDTO(node.getId(), null, node.getTargetName(), null, zero(), zero(), false,
                    null, null, node.getLevel(), node.getSort(), node.getLabel(), node.getRemark(), node.getTitle(),
                    node.getTargetName(), node.getPeriodLabel(), node.getPlannedBudget(), node.getExpectedRecovery(),
                    node.getStatus(), nodeType, null, null, null, null, null, null, null, null, List.<String>of(), node.getAlternativePurpose(), node.getWishlistId(), Boolean.TRUE.equals(node.getMainline()), node.getLaneId(), node.getLaneOrder());
        }
        if (asset == null || financials == null) {
            warnings.add("关联物品已不可用");
            return new UpgradeGraphNodeDTO(node.getId(), node.getAssetId(), node.getTargetName(), null, zero(), zero(), false,
                    null, null, node.getLevel(), node.getSort(), node.getLabel(), node.getRemark(), node.getTitle(),
                    node.getTargetName(), node.getPeriodLabel(), node.getPlannedBudget(), node.getExpectedRecovery(),
                    node.getStatus(), nodeType, null, null, null, null, null, null, null, null, warnings, node.getAlternativePurpose(), node.getWishlistId(), Boolean.TRUE.equals(node.getMainline()), node.getLaneId(), node.getLaneOrder());
        }
        LocalDate purchaseDate = financials.primaryPurchaseDate();
        if (purchaseDate == null) {
            warnings.add("缺少主商品购买日期，无法计算使用时间和购买间隔");
        }
        if (financials.primarySpend().compareTo(BigDecimal.ZERO) == 0) {
            warnings.add("缺少主商品购买金额");
        }
        Long useDays = calculateUseDays(purchaseDate, financials.mainSale() == null ? null : financials.mainSale().getSaleDate(), warnings);
        Sale mainSale = financials.mainSale();
        boolean sold = mainSale != null;
        if ("已出售".equals(asset.getStatus()) && mainSale == null) {
            warnings.add("物品状态为已出售，但未找到主商品出售记录");
        }
        return new UpgradeGraphNodeDTO(node.getId(), asset.getId(), asset.getName(), asset.getStatus(),
                financials.totalSpend(), mainSale == null ? zero() : safe(mainSale.getSalePrice()), sold,
                purchaseDate, storagePathHelper.toBrowserUrl(asset.getCoverImageUrl()), node.getLevel(), node.getSort(),
                node.getLabel(), node.getRemark(), node.getTitle(), node.getTargetName(), node.getPeriodLabel(),
                node.getPlannedBudget(), node.getExpectedRecovery(), node.getStatus(), nodeType, asset.getBrand(), asset.getModel(),
                financials.primarySpend(), financials.totalSpend(), useDays, mainSale == null ? null : mainSale.getSaleDate(),
                mainSale == null ? null : safe(mainSale.getSalePrice()), mainSale == null ? null : netIncome(mainSale), warnings,
                node.getAlternativePurpose(), node.getWishlistId(), Boolean.TRUE.equals(node.getMainline()), node.getLaneId(), node.getLaneOrder());
    }

    private UpgradeGraphLinkDTO toLinkDTO(EquipUpgradeLink link, Map<Long, EquipUpgradeNode> nodeMap,
                                           Map<Long, DeviceAsset> assets, Map<Long, AssetFinancials> financials) {
        String relationType = defaultValue(link.getRelationType(), SEQUENCE);
        if (isHorizontal(relationType)) {
            return new UpgradeGraphLinkDTO(link.getId(), link.getFromNodeId(), link.getToNodeId(), null, link.getRemark(),
                    relationType, null, null, null, "NOT_APPLICABLE");
        }
        EquipUpgradeNode from = nodeMap.get(link.getFromNodeId());
        EquipUpgradeNode to = nodeMap.get(link.getToNodeId());
        if (!isActualNode(from) || !isActualNode(to)) {
            return new UpgradeGraphLinkDTO(link.getId(), link.getFromNodeId(), link.getToNodeId(), null, link.getRemark(),
                    relationType, null, null, null, "PLAN_OR_DATA_INCOMPLETE");
        }
        AssetFinancials fromFinancials = financials.get(from.getAssetId());
        AssetFinancials toFinancials = financials.get(to.getAssetId());
        if (fromFinancials == null || toFinancials == null) {
            return new UpgradeGraphLinkDTO(link.getId(), link.getFromNodeId(), link.getToNodeId(), null, link.getRemark(),
                    relationType, null, null, null, "DATA_INCOMPLETE");
        }
        Long gap = null;
        String status = "READY";
        if (fromFinancials.primaryPurchaseDate() == null || toFinancials.primaryPurchaseDate() == null) {
            status = "DATA_INCOMPLETE";
        } else {
            gap = ChronoUnit.DAYS.between(fromFinancials.primaryPurchaseDate(), toFinancials.primaryPurchaseDate());
            if (gap < 0) {
                status = "DATE_ANOMALY";
            }
        }
        BigDecimal priceDelta = toFinancials.primarySpend().subtract(fromFinancials.primarySpend()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal replacement = fromFinancials.mainSale() == null ? null
                : toFinancials.primarySpend().subtract(netIncome(fromFinancials.mainSale())).setScale(2, RoundingMode.HALF_UP);
        if (replacement == null && "READY".equals(status)) {
            status = "WAITING_FOR_SALE";
        }
        return new UpgradeGraphLinkDTO(link.getId(), link.getFromNodeId(), link.getToNodeId(), replacement,
                link.getRemark(), relationType, gap, priceDelta, replacement, status);
    }

    private EquipUpgradeRouteDTO toRouteDTO(EquipUpgradeRoute route) {
        List<EquipUpgradeNode> nodes = nodeMapper.findByRouteId(route.getId());
        return toRouteDTO(route, nodes, buildPlanSummary(nodes, loadWishlists(nodes)));
    }

    private EquipUpgradeRouteDTO toRouteDTO(EquipUpgradeRoute route, List<EquipUpgradeNode> nodes,
                                            UpgradePlanSummaryDTO planSummary) {
        Set<Long> assetIds = nodes.stream().map(EquipUpgradeNode::getAssetId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        // 旧版路线可能只有 rootAssetId 而尚未创建节点，列表仍需能显示起点物品名称。
        if (route.getRootAssetId() != null) {
            assetIds.add(route.getRootAssetId());
        }
        Map<Long, DeviceAsset> assets = loadAssets(assetIds);
        Map<Long, AssetFinancials> financials = buildFinancials(assets.keySet());
        Map<String, Long> statuses = nodes.stream().collect(Collectors.groupingBy(
                node -> Optional.ofNullable(node.getStatus()).orElse("PLANNED"), Collectors.counting()));
        DeviceAsset root = route.getRootAssetId() == null ? null : assets.get(route.getRootAssetId());
        List<LocalDate> purchaseDates = financials.values().stream().map(AssetFinancials::primaryPurchaseDate)
                .filter(Objects::nonNull).sorted().toList();
        List<String> covers = nodes.stream().filter(node -> node.getAssetId() != null)
                .map(node -> assets.get(node.getAssetId())).filter(Objects::nonNull)
                .map(DeviceAsset::getCoverImageUrl).filter(StringUtils::hasText).map(storagePathHelper::toBrowserUrl)
                .distinct().limit(3).toList();
        return new EquipUpgradeRouteDTO(route.getId(), route.getName(), route.getRootAssetId(), route.getMainAssetId(),
                root == null ? null : root.getName(), route.getRemark(), route.getPlanYear(), route.getAnnualBudget(),
                planSummary.plannedBudget(), planSummary.expectedRecovery(), statuses, route.getUpdatedAt(),
                defaultValue(route.getRouteType(), "MIXED"), defaultValue(route.getStatus(), "ACTIVE"),
                buildActualSummary(nodes, financials), planSummary,
                purchaseDates.isEmpty() ? null : purchaseDates.get(0), purchaseDates.isEmpty() ? null : purchaseDates.get(purchaseDates.size() - 1), covers);
    }

    private boolean isActualNode(EquipUpgradeNode node) {
        return node != null && node.getAssetId() != null && NODE_ASSET.equals(defaultValue(node.getNodeType(), NODE_ASSET));
    }

    private UpgradeActualSummaryDTO buildActualSummary(List<EquipUpgradeNode> nodes, Map<Long, AssetFinancials> financials) {
        Set<Long> assetIds = nodes.stream().filter(this::isActualNode)
                .map(EquipUpgradeNode::getAssetId).filter(Objects::nonNull).collect(Collectors.toSet());
        BigDecimal total = zero();
        BigDecimal primary = zero();
        BigDecimal income = zero();
        LocalDate routeStart = null;
        LocalDate routeEnd = null;
        for (Long assetId : assetIds) {
            AssetFinancials item = financials.get(assetId);
            if (item == null) {
                continue;
            }
            total = total.add(item.totalSpend());
            primary = primary.add(item.primarySpend());
            income = income.add(item.allSalesNetIncome());
            if (item.primaryPurchaseDate() == null) {
                continue;
            }
            routeStart = routeStart == null || item.primaryPurchaseDate().isBefore(routeStart)
                    ? item.primaryPurchaseDate() : routeStart;
            // 仍在持有或缺少出售记录的物品，成本持续均摊到今天；全部出售时取最后一次出售日期。
            LocalDate itemEnd = item.mainSale() == null ? LocalDate.now() : item.mainSale().getSaleDate();
            if (itemEnd != null && (routeEnd == null || itemEnd.isAfter(routeEnd))) {
                routeEnd = itemEnd;
            }
        }
        BigDecimal net = total.subtract(income);
        // 日均成本以路线的连续实际履历为分母，避免并行持有多件物品时重复累计使用天数。
        long routeDays = routeStart == null || routeEnd == null ? 0
                : Math.max(1, ChronoUnit.DAYS.between(routeStart, routeEnd));
        BigDecimal daily = routeDays == 0 ? null : net.divide(BigDecimal.valueOf(routeDays), 2, RoundingMode.HALF_UP);
        return new UpgradeActualSummaryDTO(assetIds.size(), money(total), money(primary), money(total.subtract(primary)),
                money(income), money(net), daily);
    }

    private UpgradePlanSummaryDTO buildPlanSummary(List<EquipUpgradeNode> nodes, Map<Long, WishlistItem> wishlists) {
        BigDecimal wishlistBudget = wishlists.values().stream().map(WishlistItem::getExpectedPrice)
                .filter(Objects::nonNull).reduce(zero(), BigDecimal::add);
        BigDecimal budget = nodes.stream().filter(node -> NODE_PLANNED.equals(defaultValue(node.getNodeType(), node.getAssetId() == null ? NODE_PLANNED : NODE_ASSET)))
                .map(EquipUpgradeNode::getPlannedBudget).filter(Objects::nonNull).reduce(wishlistBudget, BigDecimal::add);
        BigDecimal recovery = nodes.stream().filter(node -> NODE_PLANNED.equals(defaultValue(node.getNodeType(), node.getAssetId() == null ? NODE_PLANNED : NODE_ASSET)))
                .map(EquipUpgradeNode::getExpectedRecovery).filter(Objects::nonNull).reduce(zero(), BigDecimal::add);
        return new UpgradePlanSummaryDTO(money(budget), money(recovery), money(budget.subtract(recovery)));
    }

    private Map<Long, WishlistItem> loadWishlists(List<EquipUpgradeNode> nodes) {
        return nodes.stream().filter(node -> NODE_WISHLIST.equals(node.getNodeType()))
                .map(EquipUpgradeNode::getWishlistId).filter(Objects::nonNull).distinct()
                .map(wishlistMapper::findById).filter(Objects::nonNull)
                .collect(Collectors.toMap(WishlistItem::getId, item -> item));
    }

    private Map<Long, AssetFinancials> buildFinancials(Collection<Long> assetIds) {
        Map<Long, AssetFinancials> result = new HashMap<>();
        for (Long assetId : assetIds) {
            List<Purchase> purchases = purchaseMapper.findByAssetId(assetId);
            List<Sale> sales = saleMapper.findByAssetId(assetId);
            BigDecimal totalSpend = purchases.stream().map(this::purchaseAmount).reduce(zero(), BigDecimal::add);
            List<Purchase> primaryPurchases = purchases.stream().filter(p -> "PRIMARY".equals(p.getType())).toList();
            BigDecimal primarySpend = primaryPurchases.stream().map(this::purchaseAmount).reduce(zero(), BigDecimal::add);
            LocalDate primaryDate = primaryPurchases.stream().map(Purchase::getPurchaseDate).filter(Objects::nonNull)
                    .min(Comparator.naturalOrder()).orElse(null);
            Sale mainSale = sales.stream().filter(s -> SALE_SCOPE_ASSET.equals(s.getSaleScope()))
                    .max(Comparator.comparing(Sale::getSaleDate, Comparator.nullsLast(Comparator.naturalOrder()))).orElse(null);
            BigDecimal allSalesIncome = sales.stream().map(this::netIncome).reduce(zero(), BigDecimal::add);
            result.put(assetId, new AssetFinancials(money(totalSpend), money(primarySpend), primaryDate, mainSale, money(allSalesIncome)));
        }
        return result;
    }

    private BigDecimal purchaseAmount(Purchase purchase) {
        return safe(purchase.getPrice()).add(safe(purchase.getShippingCost()));
    }

    private BigDecimal netIncome(Sale sale) {
        if (sale.getNetIncome() != null) {
            return sale.getNetIncome();
        }
        return safe(sale.getSalePrice()).subtract(safe(sale.getFee())).subtract(safe(sale.getShippingCost())).subtract(safe(sale.getOtherCost()));
    }

    private Long calculateUseDays(LocalDate purchaseDate, LocalDate saleDate, List<String> warnings) {
        if (purchaseDate == null) {
            return null;
        }
        LocalDate endDate = saleDate == null ? LocalDate.now() : saleDate;
        long days = ChronoUnit.DAYS.between(purchaseDate, endDate);
        if (days < 0) {
            warnings.add("出售日期早于购买日期");
        }
        return Math.max(0, days);
    }

    private void ensureReferenceIsUnique(List<EquipUpgradeNode> nodes, EquipUpgradeNode candidate) {
        for (EquipUpgradeNode existing : nodes) {
            if (Objects.equals(existing.getId(), candidate.getId())) {
                continue;
            }
            if (candidate.getAssetId() != null && candidate.getAssetId().equals(existing.getAssetId())) {
                throw invalid("同一物品不能在同一路线中重复添加");
            }
            if (candidate.getWishlistId() != null && candidate.getWishlistId().equals(existing.getWishlistId())) {
                throw invalid("同一心愿不能在同一路线中重复添加");
            }
        }
    }

    /** 心愿写入与购买转换均先锁心愿，再锁路线。 */
    private void lockSelectedWishlist(EquipUpgradeNodeRequest request) {
        if (!NODE_WISHLIST.equals(resolveNodeType(request))) {
            return;
        }
        WishlistItem item = request.getWishlistId() == null ? null : wishlistMapper.findByIdForUpdate(request.getWishlistId());
        if (item == null) {
            throw invalid("请选择有效的心愿物品");
        }
        if (item.getConvertedAssetId() != null) {
            throw invalid("该心愿已转为物品，请选择对应物品");
        }
    }

    private EquipUpgradeRoute lockRoute(Long id) {
        assetMapper.lockUpgradeRelationships();
        return Optional.ofNullable(routeMapper.findByIdForUpdate(id))
                .orElseThrow(() -> new BizException(ErrorCode.UPGRADE_ROUTE_NOT_FOUND));
    }

    private EquipUpgradeRoute requireRoute(Long id) {
        return Optional.ofNullable(routeMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.UPGRADE_ROUTE_NOT_FOUND));
    }

    private EquipUpgradeRoute requireEditableRoute(Long id) {
        EquipUpgradeRoute route = lockRoute(id);
        if (ROUTE_ARCHIVED.equals(route.getStatus())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "已归档路线只读，请先恢复为进行中");
        }
        return route;
    }

    private DeviceAsset requireAsset(Long assetId) {
        return Optional.ofNullable(assetMapper.findById(assetId))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND, "关联物品不存在"));
    }

    /** 主物品是路线展示状态，不创建新节点，故必须引用已存在的真实物品节点。 */
    private void requireAssetInRoute(Long routeId, Long assetId) {
        if (nodeMapper.findActiveByRouteAndAsset(routeId, assetId) == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "当前主物品必须先添加到这条路线");
        }
    }

    private Map<Long, DeviceAsset> loadAssets(Set<Long> assetIds) {
        if (assetIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return assetMapper.findByIds(new ArrayList<>(assetIds)).stream()
                .collect(Collectors.toMap(DeviceAsset::getId, item -> item));
    }

    private String resolveNodeType(EquipUpgradeNodeRequest request) {
        if (StringUtils.hasText(request.getNodeType())) {
            return request.getNodeType();
        }
        return request.getAssetId() != null ? NODE_ASSET : request.getWishlistId() != null ? NODE_WISHLIST : NODE_PLANNED;
    }

    private String defaultValue(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal money(BigDecimal value) {
        return safe(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** 单个真实物品的路线计算缓存，避免节点与连线使用不同的金额口径。 */
    private record AssetFinancials(BigDecimal totalSpend, BigDecimal primarySpend, LocalDate primaryPurchaseDate,
                                   Sale mainSale, BigDecimal allSalesNetIncome) {
    }
}
