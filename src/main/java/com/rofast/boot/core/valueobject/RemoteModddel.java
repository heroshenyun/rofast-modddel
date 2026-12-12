package com.rofast.boot.core.valueobject;

import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.TypeReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.CodingException;
import com.rofast.boot.common.exceptions.TooManyDataException;
import com.rofast.boot.core.memory.support.DoubleLevel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Tools;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.util.ObjectUtils;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 需要远程调用的模型的基类。
 * 它提供了从远程服务器插入、更新、删除和查询数据的方法。
 *
 * @param <T> 继承 RemoteModddel 的模型类类型。
 */
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class RemoteModddel<T extends RemoteModddel> extends Modddel<T> implements DoubleLevel<T> {

    @Override
    public String getId() {
        return null;
    }

    @Override
    public void setId(String id) {
    }

    /**
     * 获取当前模型的远程 URL。
     *
     * @return 远程 URL 字符串。
     */
    protected abstract String gainRemoteUrl();

    /**
     * 生成 HTTP 请求的请求头。
     * 请求头必须包含三个参数：Partner-Code、Timestamp 和 Access-Token。
     *
     * @return 包含 HTTP 请求所需请求头的 HttpHeaders 对象。
     */
    protected abstract HttpHeaders gainHeader(String api, Object param);

    /**
     * 生成一个 RestTemplate 对象。
     *
     * @return 新的 RestTemplate 对象。
     */
    protected RestTemplate gainRestTemplate() {
        return new RestTemplate();
    }

    protected RestTemplate gainRestTemplateAndSetEncode() {
        var template = gainRestTemplate();
        this.setRestTemplateEncode(template);
        return template;
    }

    protected void setRestTemplateEncode(RestTemplate restTemplate) {
        if (null == restTemplate || ObjectUtils.isEmpty(restTemplate.getMessageConverters())) {
            return;
        }
        List<HttpMessageConverter<?>> messageConverters = restTemplate.getMessageConverters();
        for (int i = 0; i < messageConverters.size(); i++) {
            HttpMessageConverter<?> httpMessageConverter = messageConverters.get(i);
            if (httpMessageConverter.getClass().equals(StringHttpMessageConverter.class)) {
                messageConverters.set(i, new StringHttpMessageConverter(StandardCharsets.UTF_8));
            }
        }
    }


    /**
     * 向远程服务器上的当前模型中插入一条记录。
     *
     * @param t 待插入的记录。
     * @return 已插入记录的ID。
     */
    @Override
    public String insert(T t) {
        List<String> ids = this.insert(Collections.singletonList(t));
        return ids.get(0);
    }

    /**
     * 更新远程服务器上当前模型中的一条记录。
     *
     * @param t 待更新的记录。
     * @return 已更新记录的ID。
     */
    @Override
    public String update(T t) {
        List<String> ids = this.update(Collections.singletonList(t));
        return ids.get(0);
    }

    /**
     * 保存一条记录到远程服务器上的当前模型中。
     *
     * @param t 待保存的记录。
     * @return 已保存记录的ID。
     */
    @Override
    public String save(T t) {
        throw new BusinessException("remote对象暂不支持保存操作,可以用更新/新增操作替换");
    }

    /**
     * 根据ID从远程服务器上的当前模型中删除一条记录。
     *
     * @param id 待删除记录的ID。
     */
    @Override
    public void delete(String id) {
        this.delete(Collections.singletonList(id));
    }

    /**
     * 获取跨服务连接的模型路径。
     *
     * @return 跨服务连接的模型路径。
     */
    public String gainModelPath() {
        var modelCode = this.gainModelCode();
        var parts = modelCode.split("\\.");
        return parts[parts.length - 1];
    }

    /**
     * 根据ID从远程服务器上的当前模型中获取一条记录。
     *
     * @param id 待获取记录的ID。
     * @return 获取到的记录。
     */
    @Override
    public T selectById(String id, String fields) {
        List<T> res = this.selectByIds(Collections.singletonList(id), fields);
        return switch (res.size()) {
            case 0 -> null;
            case 1 -> (T) res.get(0);
            default -> throw new TooManyDataException(
                    "按照ID:" + id + "去查找,发现不止一条数据,而ID应该是唯一的?"
            );
        };
    }

    @Override
    public T selectOne(PolishNotation polishNotation, PolishFields fields) {
        List<T> res = this.select(polishNotation, PolishConfig.of(0, 1).fields(fields));
        return Tools.isEmpty(res) ? null : res.get(0);
    }

    /**
     * 向远程服务器上的当前模型中插入多条记录。
     *
     * @param params 待插入的记录列表。
     * @return 已插入记录的ID列表。
     */
    @Override
    public List<String> insert(List<T> params) {
        String url = gainRemoteUrl() + Tools.getServicePrefix() + "/" + gainModelPath();
        HttpEntity entity = new HttpEntity(params, gainHeader("insert", params));
        var res = gainRestTemplateAndSetEncode().postForObject(url, entity, Result.class);
        assert res != null;
        return res.getList();
    }

    /**
     * 更新远程服务器上的记录列表。
     *
     * @param params 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    @Override
    public List<String> update(List<T> params) {
        String url = gainRemoteUrl() + Tools.getServicePrefix() + "/" + gainModelPath();
        HttpEntity entity = new HttpEntity(params, gainHeader("update", params));
        var resResponse = gainRestTemplateAndSetEncode().exchange(url, HttpMethod.PUT, entity, Result.class);
        var res = resResponse.getBody();
        assert res != null;
        if (res.getCode() != ModddelError.OK.code()) {
            throw new BusinessException(ModddelError.SYSTEM_ERROR, res.getMessage());
        }
        return res.getList();
    }

    /**
     * 远程对象暂不支持保存操作。
     */
    @Override
    public List<String> save(List<T> params) {
        throw new BusinessException("remote对象暂不支持保存操作,可以用更新/新增操作替换");
    }

    /**
     * 根据ID从远程服务器中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        if(Tools.isEmpty(ids)) {
            throw new BusinessException("delete不接受空参数！");
        }
        String url = gainRemoteUrl() + Tools.getServicePrefix() + "/" + gainModelPath() + "?ids={ids}";
//        var param = Map.of("ids", ids, "categoryKey", gainCategory());
        var param = new HashMap<String, Object>();
        param.put("ids", ids.stream().reduce((a,b)->a + "," +b).orElse(""));
        var category = gainCategory();
        if ( category != null) {
            url = url + "&categoryKey={category}";
            param.put("category", gainCategory());
        }
        var res = gainRestTemplateAndSetEncode()
                .exchange(url, HttpMethod.DELETE, new HttpEntity<>(gainHeader("delete", param)), Result.class, param);
        if (Objects.requireNonNull(res.getBody()).getCode() != ModddelError.OK.code()) {
            throw new BusinessException("删除失败，返回值：" + res);
        }
    }

    /**
     * 根据ID从远程服务器中查询记录。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 表示查询到的记录的对象列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        var url = new StringBuilder(gainRemoteUrl()).append(Tools.getServicePrefix()).append("/").append(gainModelPath())
                .append("?ids={ids}");
        if(Tools.isEmpty(ids)) {
            throw new BusinessException("delete不接受空参数！");
        }
        var param = new HashMap<String, Object>();
        var idsStr = ids.stream().reduce((a, b) -> a + "," + b).orElse("");
        param.put("ids", idsStr);
        if (fields != null) {
            url.append("&fields={fields}");
            param.put("fields", fields);
        }
        if (gainCategory() != null) {
            url.append("&categoryKey={category}");
            param.put("category", gainCategory());
        }
        var resString = gainRestTemplateAndSetEncode()
                .exchange(url.toString(), HttpMethod.GET, new HttpEntity<>(gainHeader("selectByIds", param)), String.class, param);
        Result<T> res = JSONObject.parseObject(resString.getBody(), gainType());
        assert res != null;
        if (res.getCode() != ModddelError.OK.code()) {
            throw new BusinessException(ModddelError.SYSTEM_ERROR, res.getMessage());
        }
        return res.getList();
    }

    /**
     * 远程对象当前不支持 selectList。可以用 select 操作替换。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        throw new BusinessException("remote对象暂不支持selectList,可以用select操作替换");
    }

    /**
     * 根据波兰表示法从远程服务中查询记录列表。
     *
     * @param polish 用于查询的波兰表示法。
     * @param config 查询配置。
     * @return 匹配查询条件的记录列表。
     */
    @Override
    public List<T> select(PolishNotation polish, PolishConfig config) {
        if (polish == null) {
            throw new RuntimeException("远程模型查询必须输入查询条件");
        }

        StringBuilder url = new StringBuilder(gainRemoteUrl())
                .append(Tools.getServicePrefix()).append("/").append(gainModelPath())
                .append("/polish?polish={polish}");

        var param = buildGetParam(url, polish, config);
        var resString = gainRestTemplateAndSetEncode()
                .exchange(url.toString(), HttpMethod.GET, new HttpEntity<>(gainHeader("select", param)), String.class, param);
        Result<T> res = JSONObject.parseObject(resString.getBody(), gainType());
        assert res != null;
        if (res.getCode() != ModddelError.OK.code()) {
            throw new BusinessException(ModddelError.SYSTEM_ERROR, res.getMessage());
        }
        return res.getList();
    }

    /**
     * 构建远程模型 GET 请求的参数。
     *
     * @param url    GET 请求的基础 URL
     * @param polish 查询中使用的波兰表示法
     * @param config 远程模型查询的配置，包括字段和分页信息。
     * @return GET 请求中包含的参数映射
     */
    private Object[] buildGetParam(StringBuilder url, PolishNotation polish, PolishConfig config) {
        var param = new ArrayList<Object>();
        param.add(polish.toString());
        if (config == null) {
            return param.toArray();
        }
        if (config.getFields() != null) {
            url.append("&fields={fields}");
            param.add(config.getFields().toString());
        }
        if (config.getFrom() != null) {
            url.append("&from={from}");
            param.add(config.getFrom() + "");
        }
        if (config.getSize() != null) {
            url.append("&size={size}");
            param.add(config.getSize() + "");
        }
        if (config.getSorts() != null && !config.getSorts().isEmpty()) {
            StringBuilder sort = new StringBuilder();
            StringBuilder desc = new StringBuilder();
            sort.append(config.getSorts().get(0).getKey());
            desc.append(config.getSorts().get(0).getValue());
            for (int i = 1; i < config.getSorts().size(); i++) {
                var s = config.getSorts().get(i);
                sort.append(",").append(s.getKey());
                desc.append(",").append(s.getValue());
            }
            url.append("&sort={sort}");
            url.append("&desc={desc}");
            param.add( sort.toString());
            param.add(desc.toString());
        }
        return param.toArray();
    }

    /**
     * 获取 Result<T> 的泛型类型信息。
     *
     * @return Result<T> 的 TypeReference。
     */
    protected TypeReference<Result<T>> gainType() {
        return new TypeReference<Result<T>>() {
        };
    }

    /**
     * 统计远程模型中匹配查询条件的记录数。
     *
     * @param polish 用于查询的波兰表示法。
     * @return 匹配查询条件的记录数。
     */
    @Override
    public Long count(PolishNotation polish) {
        if (polish == null) {
            throw new RuntimeException("远程模型查询必须输入查询条件");
        }

        StringBuilder url = new StringBuilder(gainRemoteUrl())
                .append(Tools.getServicePrefix()).append("/").append(gainModelPath())
                .append("/count?polish={polish}");

        var param = buildGetParam(url, polish, null);
        var resString = gainRestTemplateAndSetEncode()
                .exchange(url.toString(), HttpMethod.GET, new HttpEntity<>(gainHeader("count", param)), String.class, param);
        Result<T> res = JSONObject.parseObject(resString.getBody(), gainType());
        assert res != null;
        if (res.getCode() != ModddelError.OK.code()) {
            throw new BusinessException(ModddelError.SYSTEM_ERROR, res.getMessage());
        }
        return Tools.toLong(res.getData());
    }

    /**
     * 根据方法名和参数调用远程方法。
     *
     * @param methodName 待调用的远程方法名称。
     * @param param      传递给远程方法的参数。
     * @return 远程方法调用的结果字符串。
     */
    protected String generalMethod(String methodName, Map<String, Object> param) {
        String url = gainRemoteUrl() + Tools.getServicePrefix() + "/" + gainModelPath() + "/" + methodName;
        HttpEntity entity = new HttpEntity(param, gainHeader("generalMethod", param));
        return gainRestTemplateAndSetEncode().postForObject(url, entity, String.class);
    }


    /**
     * 该字段用于存储分类值。
     */
    @JsonIgnore
    protected String __categoryValue;

    /**
     * 设置当前模型的分类值。
     *
     * @param category 待设置的分类值。
     * @return 设置了分类值的当前模型实例。
     */
    @Override
    public T withCategory(String category) {
        this.__categoryValue = category;
        return (T) this;
    }

    /**
     * 获取当前模型的分类键。
     *
     * @return 当前模型的分类键字符串。
     */
    @Override
    public String gainCategoryFieldKey() {
        var domain = this.getClass().getAnnotation(DomainEntity.class);
        if (domain == null) {
            throw new CodingException("传入的对象不是modddel模型实例");
        }
        return domain.categoryKey();
    }

    /**
     * 获取当前模型的分类值。
     * 如果 __categoryValue 不为 null，则返回 __categoryValue；
     * 否则将调用 getter 方法从模型中获取分类值。
     *
     * @return 当前模型的分类值字符串。
     */
    @Override
    public String gainCategory() {
        //  显式传入优先
        if(this.__categoryValue != null) {
            return   this.__categoryValue;
        }
        var cf = this.gainCategoryFieldKey();
        if(!Tools.isEmpty(cf)) {
            return Tools.toString(this.callGetter(cf));
        }
        return null;
    }

}
