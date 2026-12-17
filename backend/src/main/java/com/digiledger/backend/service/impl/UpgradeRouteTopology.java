package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.model.entity.EquipUpgradeLink;
import com.digiledger.backend.model.entity.EquipUpgradeNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 单条路线的拓扑。计算只使用节点和显式连线，布局不会增删历史关系。
 */
final class UpgradeRouteTopology {

    static final String SEQUENCE = "SEQUENCE";
    static final String PARALLEL = "PARALLEL";
    static final String ALTERNATIVE = "ALTERNATIVE";

    private static final String GENERATION_CONFLICT = "同级对齐与前后代关系冲突，请检查相关连接";
    private static final Comparator<EquipUpgradeNode> LEGACY_ORDER = Comparator
            .comparing((EquipUpgradeNode node) -> !Boolean.TRUE.equals(node.getMainline()))
            .thenComparing(node -> Objects.requireNonNullElse(node.getSort(), 0))
            .thenComparing(node -> Objects.requireNonNullElse(node.getLevel(), 1))
            .thenComparing(EquipUpgradeNode::getId);

    private final List<EquipUpgradeNode> nodes;
    private final Map<Long, EquipUpgradeNode> nodeById;
    private final List<EquipUpgradeLink> links;
    private final Map<Long, Placement> original;
    private final List<EquipUpgradeLink> addedLinks = new ArrayList<>();
    private final Set<Long> deletedLinks = new LinkedHashSet<>();

    UpgradeRouteTopology(List<EquipUpgradeNode> nodes, List<EquipUpgradeLink> links) {
        this.nodes = new ArrayList<>(nodes);
        this.nodeById = nodes.stream().collect(Collectors.toMap(EquipUpgradeNode::getId, Function.identity()));
        this.links = new ArrayList<>(links);
        this.original = nodes.stream().collect(Collectors.toMap(EquipUpgradeNode::getId, Placement::of));
        initializeLanes();
    }

    static boolean isSequence(EquipUpgradeLink link) {
        return link.getRelationType() == null || SEQUENCE.equals(link.getRelationType());
    }

    static boolean isHorizontal(String type) {
        return PARALLEL.equals(type) || ALTERNATIVE.equals(type);
    }

    static BizException invalid(String message) {
        return new BizException(ErrorCode.VALIDATION_ERROR, message);
    }

    boolean hasNode(Long id) {
        return nodeById.containsKey(id);
    }

    EquipUpgradeNode node(Long id) {
        EquipUpgradeNode node = nodeById.get(id);
        if (node == null) {
            throw new BizException(ErrorCode.UPGRADE_NODE_NOT_FOUND);
        }
        return node;
    }

    EquipUpgradeLink link(Long id) {
        return links.stream().filter(link -> Objects.equals(link.getId(), id)).findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.UPGRADE_LINK_NOT_FOUND));
    }

    List<EquipUpgradeNode> nodes() {
        return nodes;
    }

    List<EquipUpgradeLink> links() {
        return links;
    }

    List<EquipUpgradeNode> updatedNodes() {
        return nodes.stream().filter(node -> !Placement.of(node).equals(original.get(node.getId()))).toList();
    }

    List<EquipUpgradeLink> addedLinks() {
        return addedLinks;
    }

    Set<Long> deletedLinks() {
        return deletedLinks;
    }

    boolean sameLane(Long first, Long second) {
        return Objects.equals(node(first).getLaneId(), node(second).getLaneId());
    }

    void addNode(EquipUpgradeNode node, EquipUpgradeNode laneAnchor) {
        nodes.add(node);
        nodeById.put(node.getId(), node);
        if (laneAnchor == null) {
            assignNewLane(List.of(node), node.getId());
        } else {
            assignLane(List.of(node), laneAnchor);
        }
    }

    void assignLane(List<EquipUpgradeNode> moved, EquipUpgradeNode anchor) {
        for (EquipUpgradeNode member : moved) {
            member.setLaneId(anchor.getLaneId());
            member.setLaneOrder(anchor.getLaneOrder());
        }
    }

    void assignNewLane(List<EquipUpgradeNode> members, Long laneId) {
        int nextLaneOrder = nodes.stream().map(EquipUpgradeNode::getLaneOrder).filter(Objects::nonNull)
                .max(Integer::compareTo).orElse(-1) + 1;
        Set<Long> existingLanes = nodes.stream().map(EquipUpgradeNode::getLaneId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Long assignedId = laneId;
        if (existingLanes.contains(assignedId)) {
            // 分开旧列时，后段首节点可能正是该列标识的来源。
            assignedId = members.stream().map(EquipUpgradeNode::getId).filter(id -> !existingLanes.contains(id))
                    .findFirst().orElse(-laneId);
            while (existingLanes.contains(assignedId)) {
                assignedId--;
            }
        }
        for (EquipUpgradeNode member : members) {
            member.setLaneId(assignedId);
            member.setLaneOrder(nextLaneOrder);
        }
    }

    List<EquipUpgradeLink> incoming(Long id) {
        return links.stream().filter(UpgradeRouteTopology::isSequence)
                .filter(link -> id.equals(link.getToNodeId()) && nodeById.containsKey(link.getFromNodeId()))
                .toList();
    }

    List<EquipUpgradeLink> outgoing(Long id) {
        return links.stream().filter(UpgradeRouteTopology::isSequence)
                .filter(link -> id.equals(link.getFromNodeId()) && nodeById.containsKey(link.getToNodeId()))
                .toList();
    }

    List<EquipUpgradeNode> sameLaneSuffix(EquipUpgradeNode start) {
        Set<Long> visited = new LinkedHashSet<>();
        ArrayDeque<Long> visit = new ArrayDeque<>();
        visit.add(start.getId());
        while (!visit.isEmpty()) {
            Long id = visit.removeFirst();
            if (visited.add(id)) {
                outgoing(id).stream().map(EquipUpgradeLink::getToNodeId)
                        .filter(target -> sameLane(start.getId(), target)).forEach(visit::add);
            }
        }
        return visited.stream().map(this::node).toList();
    }

    EquipUpgradeNode tail(List<EquipUpgradeNode> suffix) {
        Set<Long> ids = suffix.stream().map(EquipUpgradeNode::getId).collect(Collectors.toSet());
        List<EquipUpgradeNode> tails = suffix.stream()
                .filter(node -> outgoing(node.getId()).stream().noneMatch(link -> ids.contains(link.getToNodeId())))
                .toList();
        if (tails.size() != 1) {
            throw invalid("待插入的设备列存在分叉，无法确定唯一的末代");
        }
        return tails.get(0);
    }

    void removeNode(EquipUpgradeNode node) {
        List<EquipUpgradeLink> incident = links.stream().filter(link -> node.getId().equals(link.getFromNodeId())
                || node.getId().equals(link.getToNodeId())).toList();
        incident.forEach(this::removeLink);
        nodes.remove(node);
        nodeById.remove(node.getId());
    }

    void removeLink(EquipUpgradeLink link) {
        links.remove(link);
        deletedLinks.add(link.getId());
    }

    boolean hasSequence(Long from, Long to) {
        return outgoing(from).stream().anyMatch(link -> to.equals(link.getToNodeId()));
    }

    EquipUpgradeLink addLink(Long from, Long to, String type, String remark) {
        if (from.equals(to)) {
            throw invalid("关联节点不能连接自身");
        }
        boolean horizontal = isHorizontal(type);
        boolean exists = links.stream().anyMatch(link -> {
            boolean same = from.equals(link.getFromNodeId()) && to.equals(link.getToNodeId());
            boolean reversed = from.equals(link.getToNodeId()) && to.equals(link.getFromNodeId());
            return horizontal ? isHorizontal(link.getRelationType()) && (same || reversed)
                    : isSequence(link) && same;
        });
        if (exists) {
            throw invalid("升级关系已存在");
        }

        EquipUpgradeLink link = new EquipUpgradeLink();
        link.setRouteId(node(from).getRouteId());
        link.setFromNodeId(from);
        link.setToNodeId(node(to).getId());
        link.setRelationType(type);
        link.setRemark(remark);
        link.setIsDeleted(0);
        links.add(link);
        addedLinks.add(link);
        return link;
    }

    /**
     * 旧图按保存的升级边取链。主链优先使用同列，其余有效关系保留为跨列边。
     * 使用起始节点 ID 生成稳定列标识，读取不会回写数据库。
     */
    private void initializeLanes() {
        List<EquipUpgradeNode> legacy = nodes.stream().filter(node -> node.getLaneId() == null)
                .sorted(LEGACY_ORDER).toList();
        if (legacy.isEmpty()) {
            return;
        }
        Set<Long> legacyIds = legacy.stream().map(EquipUpgradeNode::getId).collect(Collectors.toSet());
        Set<Long> connected = new HashSet<>();
        Map<Long, Long> next = new HashMap<>();
        Set<Long> hasPrevious = new HashSet<>();
        List<EquipUpgradeLink> sequence = new ArrayList<>();
        for (EquipUpgradeLink link : links) {
            if (legacyIds.contains(link.getFromNodeId()) && legacyIds.contains(link.getToNodeId())) {
                connected.add(link.getFromNodeId());
                connected.add(link.getToNodeId());
                if (isSequence(link)) {
                    sequence.add(link);
                }
            }
        }
        sequence.sort(Comparator.comparing((EquipUpgradeLink link) ->
                        !Boolean.TRUE.equals(node(link.getToNodeId()).getMainline()))
                .thenComparing(link -> node(link.getFromNodeId()), LEGACY_ORDER)
                .thenComparing(link -> node(link.getToNodeId()), LEGACY_ORDER));
        for (EquipUpgradeLink link : sequence) {
            if (!next.containsKey(link.getFromNodeId()) && hasPrevious.add(link.getToNodeId())) {
                next.put(link.getFromNodeId(), link.getToNodeId());
            }
        }
        int order = nodes.stream().map(EquipUpgradeNode::getLaneOrder).filter(Objects::nonNull)
                .max(Integer::compareTo).orElse(-1) + 1;
        List<EquipUpgradeNode> starts = legacy.stream().filter(node -> !hasPrevious.contains(node.getId())).toList();
        List<EquipUpgradeNode> candidates = new ArrayList<>(starts);
        candidates.addAll(legacy);
        for (EquipUpgradeNode start : candidates) {
            if (start.getLaneId() != null) {
                continue;
            }
            for (Long id = start.getId(); id != null && node(id).getLaneId() == null; id = next.get(id)) {
                EquipUpgradeNode item = node(id);
                item.setLaneId(start.getId());
                item.setLaneOrder(order);
                if (connected.contains(id)) {
                    item.setLevel(1);
                }
            }
            order++;
        }
    }

    /**
     * 先合并横向等高节点，再按拓扑顺序推导每组最低代际。已存在的位置作为下界，
     * 移动操作可放开所选节点的下界。旧图冲突时保留连线和可显示位置并给出提示。
     */
    List<String> layout(boolean strict) {
        Map<Long, Long> parent = new HashMap<>();
        nodes.forEach(node -> parent.put(node.getId(), node.getId()));
        boolean dangling = false;
        for (EquipUpgradeLink link : links) {
            if (!usable(link) || (!isHorizontal(link.getRelationType()) && !isSequence(link))) {
                dangling = true;
                continue;
            }
            if (isHorizontal(link.getRelationType())) {
                parent.put(root(parent, link.getToNodeId()), root(parent, link.getFromNodeId()));
            }
        }
        Map<Long, Long> level = new HashMap<>();
        Map<Long, Integer> incoming = new HashMap<>();
        Map<Long, Set<Long>> outgoing = new HashMap<>();
        Map<Long, Set<Long>> lanesByGroup = new HashMap<>();
        boolean conflict = false;
        for (EquipUpgradeNode node : nodes) {
            Long group = root(parent, node.getId());
            level.merge(group, (long) Math.max(1, Objects.requireNonNullElse(node.getLevel(), 1)), Math::max);
            incoming.put(group, 0);
            if (!lanesByGroup.computeIfAbsent(group, ignored -> new HashSet<>()).add(node.getLaneId())) {
                conflict = true;
            }
        }
        for (EquipUpgradeLink link : links) {
            if (isSequence(link) && usable(link)) {
                Long from = root(parent, link.getFromNodeId());
                Long to = root(parent, link.getToNodeId());
                if (outgoing.computeIfAbsent(from, ignored -> new HashSet<>()).add(to)) {
                    incoming.merge(to, 1, Integer::sum);
                }
            }
        }

        PriorityQueue<Long> ready = new PriorityQueue<>(Comparator.<Long>comparingLong(level::get).thenComparingLong(id -> id));
        incoming.forEach((group, count) -> {
            if (count == 0) {
                ready.add(group);
            }
        });
        Map<Long, Set<Long>> occupiedRows = new HashMap<>();
        int visited = 0;
        while (!ready.isEmpty()) {
            Long from = ready.remove();
            visited++;
            long row = level.get(from);
            Set<Long> lanes = lanesByGroup.get(from);
            // 历史跨列关系可以使同列分段分别到达同一代，按最早空行放置。
            while (lanes.stream().anyMatch(occupiedRows.getOrDefault(row, Set.of())::contains)) {
                row++;
            }
            level.put(from, row);
            occupiedRows.computeIfAbsent(row, ignored -> new HashSet<>()).addAll(lanes);
            for (Long to : outgoing.getOrDefault(from, Set.of())) {
                level.merge(to, level.get(from) + 1, Math::max);
                if (incoming.merge(to, -1, Integer::sum) == 0) {
                    ready.add(to);
                }
            }
        }
        conflict = conflict || visited != incoming.size() || level.values().stream().anyMatch(value -> value > Integer.MAX_VALUE);
        if (strict && conflict) {
            throw invalid(GENERATION_CONFLICT);
        }
        if (conflict) {
            restoreLegacyRows();
        } else {
            nodes.forEach(node -> node.setLevel(level.get(root(parent, node.getId())).intValue()));
        }
        normalizeLaneOrder();

        List<String> warnings = new ArrayList<>();
        if (conflict) {
            warnings.add(GENERATION_CONFLICT);
        }
        if (dangling) {
            warnings.add("存在端点不可用或类型无法识别的历史升级关系，请检查路线");
        }
        return warnings;
    }

    private void restoreLegacyRows() {
        Map<Long, Integer> lastRow = new HashMap<>();
        List<EquipUpgradeNode> ordered = nodes.stream().sorted(Comparator.comparingInt(this::savedRow)
                .thenComparing(EquipUpgradeNode::getId)).toList();
        for (EquipUpgradeNode node : ordered) {
            int previous = lastRow.getOrDefault(node.getLaneId(), 0);
            int row = Math.max(savedRow(node), previous == Integer.MAX_VALUE ? previous : previous + 1);
            node.setLevel(row);
            lastRow.put(node.getLaneId(), row);
        }
    }

    private int savedRow(EquipUpgradeNode node) {
        Placement saved = original.get(node.getId());
        return Math.max(1, saved != null && saved.level() != null ? saved.level() : Objects.requireNonNullElse(node.getLevel(), 1));
    }

    private boolean usable(EquipUpgradeLink link) {
        return nodeById.containsKey(link.getFromNodeId()) && nodeById.containsKey(link.getToNodeId());
    }

    private Long root(Map<Long, Long> parent, Long id) {
        while (!id.equals(parent.get(id))) {
            Long grandparent = parent.get(parent.get(id));
            parent.put(id, grandparent);
            id = grandparent;
        }
        return id;
    }

    private void normalizeLaneOrder() {
        Map<Long, Integer> orders = new HashMap<>();
        nodes.stream().sorted(Comparator.comparing(EquipUpgradeNode::getLaneOrder)
                        .thenComparing(EquipUpgradeNode::getLaneId))
                .forEach(node -> orders.computeIfAbsent(node.getLaneId(), ignored -> orders.size()));
        for (EquipUpgradeNode node : nodes) {
            int order = orders.get(node.getLaneId());
            node.setLaneOrder(order);
            node.setSort(order);
        }
        nodes.sort(Comparator.comparing(EquipUpgradeNode::getLevel)
                .thenComparing(EquipUpgradeNode::getLaneOrder).thenComparing(EquipUpgradeNode::getId));
    }

    private record Placement(Integer level, Integer sort, Long laneId, Integer laneOrder) {
        private static Placement of(EquipUpgradeNode node) {
            return new Placement(node.getLevel(), node.getSort(), node.getLaneId(), node.getLaneOrder());
        }
    }
}
