package com.rofast.boot.common.result;

import lombok.Data;

import java.util.List;

/**
 * This class is used to normalized represents the result of a restful api call.
 * It encapsulates the response data and status of a restful api call.
 *
 * @param <T> The type of the data contained in the result.
 */
@Data
@SuppressWarnings("rawtypes")
public class Result<T> {

    private int code;

    /**
     * This Field is used to storage the illustrative message of the Http response.
     * You can set it for yourself or use the 'msg' in enumeration class which named 'ModddelError'.
     *
     * @see ModddelError
     */
    private String message;

    /**
     * This Field is used to storage the data of the Http response.
     * It can be any type, no restrictions.
     */
    private T data;

    /**
     * This Field is used to storage the data of the Http response.
     * It can only be type of List, but there are no restrictions on the types of elements in List.
     */
    private List<T> list;

    /**
     * This Field is used to storage the number of the data in database when you use paging.
     * This Field can be used by front-end programmers to handle paging.
     */
    private Long total;

    private Boolean notReturn;

    /**
     * This method can change your data which type is List to standard structure of the Result class defined when success.
     *
     * @param list The data which type is List.
     * @param <T>  The type of the List's element.
     * @return A Http response conforming to the standard defined by the Result class with field list, code(200),
     * message.
     */
    public static <T> Result<T> okWithList(List<T> list) {
        Result<T> res = new Result<T>();
        res.code = ModddelError.OK.code();
        res.message = ModddelError.OK.msg();
        res.list = list;
        return res;
    }

    /**
     * This method can change your data with any type to standard structure of the Result class defined when success.
     *
     * @param obj The data with any type.
     * @param <T> The type of the data's type.
     * @return A Http response conforming to the standard defined by the Result class with field data, code(200),
     * message.
     */
    public static <T> Result<T> okWithObj(T obj) {
        Result<T> res = new Result<T>();
        res.code = ModddelError.OK.code();
        res.message = ModddelError.OK.msg();
        res.data = obj;
        return res;
    }

    /**
     * This method can change your data which type is List to standard structure of the Result class defined when success.
     * Compared with method which named okWithList in current class, this method sets the total value of the
     * normalized result based on the param which named total you passed in.
     *
     * @param list  The data which type is List.
     * @param total The number of the data in database
     * @param <T>   The type of the List's element.
     * @return A Http response conforming to the standard defined by the Result class with field total, code(200),
     * message.
     */
    public static <T> Result<T> okWithPage(List<T> list, Long total) {
        Result<T> res = new Result<T>();
        res.code = ModddelError.OK.code();
        res.message = ModddelError.OK.msg();
        res.list = list;
        res.total = total;

        return res;
    }

    public static Result serverError(String message) {
        Result<Object> res = new Result<>();
        res.code = ModddelError.SYSTEM_ERROR.code();
        res.message = message;
        return res;
    }

    public static Result error(int code, String message) {
        Result<Object> res = new Result<>();
        res.code = code;
        res.message = message;
        return res;
    }

    public static Result notReturn() {
        Result res = new Result<>();
        res.notReturn = true;
        return res;
    }
}
