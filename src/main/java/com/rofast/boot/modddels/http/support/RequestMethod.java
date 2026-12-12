package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

/**
 * This enumeration class defines the http request method in the project.
 * This enumeration is often used with @WebInterface.
 */
public enum RequestMethod implements Selection {
    POST,

    DELETE,

    PUT,


    GET,

    SSE,

    WS;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(POST, "POST"),
                new SelectionItem(DELETE, "DELETE"),
                new SelectionItem(PUT, "PUT"),
                new SelectionItem(GET, "GET"),
                new SelectionItem(SSE, "SSE"),
                new SelectionItem(WS, "WS")
        );
    }
}
