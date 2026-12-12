package com.rofast.boot.polish;

import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.tools.Tools;
import lombok.Data;

import java.util.*;

/**
 * Configuration class for the Polish query.
 * <br/>
 * This class provides configuration fields and methods for scaffolding when performing Polish queries,
 * including functions such as pagination, query fields, and sorting.
 * <br/>
 * Multiple methods allow chained calls.
 * <br/>
 * For example:
 * <br/>
 * This class is usually used to generate the specified configuration object in other methods involving Polish queries.
 * They will generate database statements based on this configuration object.
 * <pre>
 *     {@code
 *     var list = this.select(polish, PolishConfig.all().fields("123"));
 *     }
 * </pre>
 */
@Data
public class PolishConfig {

    /**
     * The field to be queried.
     *
     * @see PolishFields
     */
    private PolishFields fields;

    /**
     * The starting data index during pagination query.
     */
    private Integer from;

    /**
     * The number of query data entries during pagination query.
     */
    private Integer size;

    /**
     * This field represents the condition for sorting by field.
     * In the list, the sorting priority increases from front to back, and the field with the highest priority is sorted first.
     * Every element in list is a map entry which represents a field name and sort order.
     * Its key is the field name and value means sort order which default true means descending order.
     */
    private List<Map.Entry<String, Boolean>> sorts;

    /**
     * The construct method, initialize the start index and obtain the number of data entries.
     * The default configuration is to obtain 20 pieces of data starting from subscript 0.
     *
     * @param from The start index.
     * @param to   The number of data entries
     */
    private PolishConfig(Integer from, Integer to) {
        this.from = from == null ? 0 : from;
        this.size = to == null ? 20 : to;
    }

    /**
     * Generate the configuration for obtaining all the data.
     *
     * @return The configuration object.
     */
    public static PolishConfig all() {
        return new PolishConfig(0, Integer.MAX_VALUE);
    }

    /**
     * Generate the default configuration.
     *
     * @return The configuration object.
     */
    public static PolishConfig of() {
        return new PolishConfig(0, 20);
    }

    /**
     * Generate the configuration that specifies the starting index and the amount of data to be obtained
     *
     * @param from The start index.
     * @param size The number of data entries.
     * @return The configuration object.
     */
    public static PolishConfig of(Integer from, Integer size) {
        return new PolishConfig(from, size);
    }

    /**
     * Set current configuration that specifies the starting index and the amount of data to be obtained
     *
     * @param from The start index.
     * @param size The number of data entries.
     * @return The configuration object.
     */
    public PolishConfig limit(Integer from, Integer size) {
        this.from = from;
        this.size = size;
        return this;
    }

    /**
     * Set the sorting by a certain field and sorting order for the current configuration.
     *
     * @param sortField The field used for sorting.
     * @param desc      Sort order, the default is descending sort.
     * @return The configuration object after set.
     */
    public PolishConfig sort(String sortField, Boolean desc) {
        if (Tools.isEmpty(sortField)) {
            return this;
        }
        if (this.sorts == null) {
            this.sorts = new LinkedList<>();
        }
        //desc == null也默认是true
        this.sorts.add(new AbstractMap.SimpleEntry<>(sortField, !Boolean.FALSE.equals(desc)));
        return this;
    }

    public PolishConfig sort(String sortFields, String descValues) {
        if (Tools.isEmpty(sortFields)) {
            return this;
        }
        String[] fieldArr = sortFields.split(",");
        String[] descArr = descValues == null ? new String[0] : descValues.split(",");
        for (int i = 0; i < fieldArr.length; i++) {
            String field = fieldArr[i].trim();
            if (field.isEmpty()) {
                continue;
            }
            boolean desc = i >= descArr.length || !"false".equalsIgnoreCase(descArr[i].trim());
            sort(field, desc);
        }
        return this;
    }

    /**
     * Set the query field for the current configuration.
     *
     * @param fields The field to query. Separate multiple fields with ','.
     * @return The configuration object after set.
     */
    public PolishConfig fields(String fields) {
        this.setFields(new PolishFields(fields));
        return this;
    }

    /**
     * Set the query field for the current configuration.
     *
     * @param fields The list of fields to query.
     * @return The configuration object after set.
     */
    public PolishConfig fields(List<String> fields) {
        this.setFields(new PolishFields(fields));
        return this;
    }

    /**
     * Set the query field for the current configuration.
     *
     * @param fields The fields to query.
     * @return The configuration object after set.
     */
    public PolishConfig fields(PolishFields fields) {
        this.setFields(fields);
        return this;
    }


    /**
     * Sort the two memory models according to the currently configured sorting rules
     *
     * @param a The memory model object that calls the comparison method.
     * @param b The memory model object as a comparison parameter.
     * @return The comparison result.
     * @see LocalModddel
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public int compare(LocalModddel a, LocalModddel b) {
        if (sorts == null || sorts.isEmpty()) {
            return a.compareTo(b);
        }
        for (var sort : sorts) {
            var ca = (Comparable) a.callGetter(sort.getKey());
            var cb = (Comparable) b.callGetter(sort.getKey());
            if (ca == null && cb == null) {
                continue;
            } else if (ca == null) {
                //认为空值靠后
                return sort.getValue() ? -1 : 1;
            } else if (cb == null) {
                return sort.getValue() ? 1 : -1;
            }

            var res = ca.compareTo(cb);
            if (res != 0) {
                return sort.getValue() ? -1 * res : res;
            }
        }
        return a.compareTo(b);
    }

}
