package com.rofast.boot.core.db;


import com.rofast.boot.common.anno.NeverUpdate;
import com.rofast.boot.common.anno.WebInterface;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.modddels.data.ModddelDataPreparer;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.repository.SqlDialectResolver;
import com.rofast.boot.tools.*;
import com.rofast.boot.common.anno.field.Many2One;
import com.rofast.boot.common.anno.field.One2Many;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.anno.field.ListStrField;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 树形数据库模型的基类。
 * 它继承 DbModddel 类，包含支持层级结构的额外字段和方法。
 *
 * @param <T> 继承 TreeDbModddel 的实体类型
 */
@Getter
@Setter
@ToString
@SuppressWarnings({"unchecked", "rawtypes"})
public abstract class TreeDbModddel<T extends TreeDbModddel> extends DbModddel<T> {


    /**
     * 树形结构中父元素的ID。
     */
    @NeverUpdate
    @StringField(name = "父ID")
    private String parentId;

    /**
     * 元素在树形结构中的路径，存储从根节点到当前节点的ID列表。
     */
    @NeverUpdate
    @ListStrField(name = "路径", length = 1000)
    private List<String> path;

    /**
     * 该字段用于存储树形结构中当前元素的父元素。
     * 它用于建立元素之间的层级关系。
     */
    @Many2One(name = "父级元素", refKey = "parentId")
    private T parent;

    /**
     * 该字段用于存储树形结构中当前元素的子元素列表。
     */
    @One2Many(name = "子级元素", refKey = "parentId")
    private List<T> children;


    /**
     * 将元素在树形结构中移动到新的父节点下。
     * 会自动维护 path 字段的级联更新。
     * 注意：因为 parentId 被 @NeverUpdate 修饰，所以需要直接拼 SQL 绕过限制。
     *
     * @param id           待移动节点的ID
     * @param newParentId  新父节点的ID，传 null 或空表示移动到根节点
     * @throws BusinessException 当节点不存在、父节点不存在、循环引用等情况时抛出异常
     */
    public void moveNode(String id, String newParentId) {
        if (Tools.isEmpty(id)) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "节点ID不能为空");
        }
        
        // 获取当前节点
        var currentNode = selectById(id, "path,parentId");
        if (currentNode == null) {
            throw new BusinessException(ModddelError.NOT_FOUND, "节点不存在: " + id);
        }
        
        // 检查是否真的需要移动
        if (java.util.Objects.equals(currentNode.getParentId(), newParentId)) {
            return;
        }
        
        // 不能移动到自身
        if (id.equals(newParentId)) {
            throw new BusinessException(ModddelError.OPERATION_NOT_ALLOWED, "不能将节点移动到自身下");
        }
        
        List<String> oldPath = currentNode.getPath();
        String oldPathStr = oldPath != null ? String.join(",", oldPath) : "";
        String newPathStr;
        String table = gainModel().getTable();
        
        if (Tools.isEmpty(newParentId)) {
            // 移动到根节点
            newPathStr = id;
            // 走仓储绕过 @NeverUpdate（SQL 由方言实现生成）
            gainDbRepository().updateTreeParent(table, null, newPathStr, id);
        } else {
            // 获取新父节点
            var newParent = selectById(newParentId, "path");
            if (newParent == null) {
                throw new BusinessException(ModddelError.NOT_FOUND, "父节点不存在: " + newParentId);
            }
            
            // 防止循环引用
            if (newParent.getPath() != null && newParent.getPath().contains(id)) {
                throw new BusinessException(ModddelError.OPERATION_NOT_ALLOWED, 
                    "不能将节点移动到其子节点下，会造成循环引用");
            }
            
            // 计算新 path
            String parentPathStr = newParent.getPath() != null ? String.join(",", newParent.getPath()) : "";
            newPathStr = Tools.isEmpty(parentPathStr) 
                ? newParentId + "," + id
                : parentPathStr + "," + id;
            
            // 走仓储绕过 @NeverUpdate（SQL 由方言实现生成）
            gainDbRepository().updateTreeParent(table, newParentId, newPathStr, id);
        }
        
        // 级联更新所有子节点的 path
        if (!Tools.isEmpty(oldPathStr) && !oldPathStr.equals(newPathStr)) {
            cascadeUpdateChildrenPath(oldPathStr, newPathStr);
        }
    }
    
    /**
     * 级联更新子节点的 path。
     *
     * @param oldPathPrefix 旧的 path 前缀
     * @param newPathPrefix 新的 path 前缀
     */
    private void cascadeUpdateChildrenPath(String oldPathPrefix, String newPathPrefix) {
        var table = gainModel().getTable();
        gainDbRepository().cascadeTreePath(table, oldPathPrefix, newPathPrefix);
    }

    /**
     * 在树形结构中向当前元素添加子元素。
     * 在插入之前会先生成ID并拼接好path，确保数据完整性。
     */
    @Override
    public List<String> insert(List<T> datas) {
        IReadOnlyDefine define = this.gainModel();
        var preparer = this.env(ModddelDataPreparer.class);
        
        // 1. 先生成ID
        var ids = preparer.checkOrGenId(define, datas);
        
        // 2. 拼接path（此时所有数据都已有ID）
        for (var data : datas) {
            if (Tools.isEmpty(data.getParentId())) {
                data.setPath(List.of(data.getId()));
            } else {
                var parent = selectById(data.getParentId(), "path");
                if (parent == null) {
                    throw new BusinessException(ModddelError.OPERATION_NOT_ALLOWED, "找不到父元素,id:" + data.getParentId());
                }
                var newPath = new ArrayList<>(parent.getPath());
                newPath.add(data.getId());
                data.setPath(newPath);
            }
        }
        
        // 3. 以下是DbModddel.insert()的原有逻辑
        if (Tools.eq(define.getIdFrom(), com.rofast.boot.modddels.env.support.IdSource.EXTERNAL)) {
            checkIdExists(ids);
        }
        preparer.validCheckForInsert(define, datas);
        preparer.setDefaultValueForInsert(define, datas);
        gainMultiQueryHandler().checkOne2OneExclusivity(define, datas, true);
        List<DbModddel> list = datas.stream().peek(v -> {
            String auditBy = ThreadLocalTools.gainAuditBy();
            if (auditBy != null) {
                v.setCrtBy(auditBy);
            }
            if (ThreadLocalTools.getUserId() != null) {
                v.setCrtId(ThreadLocalTools.getUserId());
            }
            if (Boolean.TRUE.equals(define.getTenantIsolated()) && ThreadLocalTools.getTntId() != null) {
                v.setTntId(ThreadLocalTools.getTntId());
            }
            v.setCrtAt(LocalDateTime.now());
            v.setDelAt(Tools.NOT_DEL_TIME);
        }).collect(java.util.stream.Collectors.toList());
        var count = this.gainDbRepository().insert(define, list);
        if (count <= 0) {
            throw new com.rofast.boot.common.exceptions.SystemException("新增异常,请检查" + gainModelCode() + " IDS是否存在:" + ids);
        }
        return ids;
    }

    /**
     * 根据ID列表从数据库中删除记录。
     * 它构建 SQL 语句来查找给定ID的所有后代记录，并将它们标记为已删除。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        checkWritePermission(ids);

        var idsToDelete = new ArrayList<String>();
        for (var id : ids) {
            idsToDelete.addAll(gainDbRepository().selectTreeDescendantIds(gainModel(), id));
        }
        super.delete(idsToDelete);
    }

    /**
     * 查询树形结构中给定节点ID的父节点。
     *
     * @param id 待查询节点的ID。
     * @param fields     每个节点待查询的字段。
     * @return 父节点列表，列表元素的索引按从顶层节点、中间节点到自身节点的顺序从 0 开始存储。
     */
    public List<T> selectParents(String id, PolishFields fields) {
        if (Tools.anyEmpty(id, fields)) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "ID/查询字段不可少");
        }
        var self = selectById(id, "path");
        fields.addField(ID);
        fields.addField("parentId");
        fields.addField("path");
        var fieldsSql = quoteFields(InjectTools.sqlField(fields.toString()));
        var pathStr = self.getPath() != null ? String.join(",", self.getPath()) : "";
        var dbData = gainDbRepository().selectTreeNodesByPath(gainModel(), fieldsSql, pathStr);
        List params = Convertor.dbToModddelList(gainModelCode(), dbData);
        params.sort((a, b) -> ((T)a).getPath().size() - ((T)b).getPath().size());

        return applyPostFilter(params);
    }

    /**
     * 根据指定ID和字段查询子节点。
     *
     * @param fields     待查询的字段。
     * @return 当前节点及其子节点的树形结构数据。
     */
    public T selectChildren(String id, PolishFields fields) {
        if (Tools.anyEmpty(id, fields)) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "ID/查询字段不可少");
        }
        fields.addField(ID);
        fields.addField("parentId");
        fields.addField("path");
        var fieldsSql = quoteFields(InjectTools.sqlField(fields.toString()));
        var dbData = gainDbRepository().selectTreeDescendants(gainModel(), fieldsSql, id);
        List params = Convertor.dbToModddelList(gainModelCode(), dbData);
        params = applyPostFilter(params);
        var top = findTopAndRemove(params, id);
        grow((T)top, params, params.size() + 10);
        return (T)top;
    }

    /**
     * 逗号分隔的字段串逐个加方言引号（仓储树查询要求 fieldsSql 已 quote）。
     */
    private static String quoteFields(String fieldsSql) {
        var dialect = SqlDialectResolver.dialect();
        var parts = fieldsSql.split(",");
        var sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(dialect.quote(parts[i].trim()));
        }
        return sb.toString();
    }


    /**
     * TODO  看不懂这一块代码，后续AI查询并且debug
     * 查找具有给定ID的第一个元素并将其从列表中移除。
     *
     * @param params         元素列表。
     * @param id 待查找并移除元素的ID。
     * @return 从列表中找到并移除的第一个元素。
     */
    private T findTopAndRemove(List<T> params, String id) {
        T want = null;
        for (var org : params) {
            if (org.getId().equals(id)) {
                want = org;
                break;
            }
        }
        params.remove(want);
        return want;
    }

    /**
     * 将元素列表转换为树形结构。
     * 它使用递归和深度优先搜索（DFS）来构建树。
     *
     * @param parent   待添加子元素的父元素。
     * @param material 用于从父元素构建树的元素列表。
     * @param maxTimes 最大递归次数，用于防止无限循环和栈溢出。
     *                 因为每个元素需要被调用一次，
     *                 建议设置大于等于 material 长度的值。
     */
    @SuppressWarnings({"unchecked"})
    private void grow(T parent, List<T> material, int maxTimes) {
        if (maxTimes-- < 0) {
            return;
        }
        material.removeIf(i -> {
            var son = parent.getId().equals(i.getParentId());
            if (son) {
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(i);
                return true;
            }
            return false;
        });
        if (Tools.anyEmpty(parent.getChildren(), material)) {
            return;
        }
        for (var child : parent.getChildren()) {
            grow((T) child, material, maxTimes);
        }
    }

    @WebInterface(name = "查询子节点",method = RequestMethod.GET)
    public Result<T> selectChildren(Map<String,Object> param) {
        var id = Tools.toString(param.get("id"));
        var fields = Tools.toString(param.get("fields"));
        return Result.okWithObj(selectChildren(id, new PolishFields(fields)));
    }

    @WebInterface(name = "查询父节点",method = RequestMethod.GET)
    public Result<T> selectParents(Map<String,Object> param) {
        var id = Tools.toString(param.get("id"));
        var fields = Tools.toString(param.get("fields"));
        return Result.okWithList(selectParents(id, new PolishFields(fields)));
    }


    /**
     * 根据键在当前树节点中调用字段的 setter 方法。
     *
     * @param field 待设置的字段。
     * @param value 待设置的字段值。
     */
    @Override
    public void callSetter(IReadOnlyField field, Object value) {
        switch (field.getKey()) {
            case "parent":
                setParent((T) value);
                break;
            case "children":
                setChildren((List<T>) value);
                break;
            default:
                super.callSetter(field, value);
        }
    }
}

