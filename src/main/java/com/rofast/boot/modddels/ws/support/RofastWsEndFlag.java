package com.rofast.boot.modddels.ws.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum RofastWsEndFlag implements Selection {
    
    pending,
    
    end;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(pending, "还有后续消息"),
                new SelectionItem(end, "最后一条消息")
        );
    }
}
