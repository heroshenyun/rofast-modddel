package com.rofast.boot.modddels.embed.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;

@ModddelInterface
public interface EmbeddingModel {

    String encode(String text);

    int dimension();
}
