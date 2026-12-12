package com.rofast.boot.modddels.view;

import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.IdSource;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Authorize()
@DomainEntity(code = "query-favorite", name = "用户收藏", table = "z_view_query_favorite")
public class QueryFavorite extends DbModddel<QueryFavorite> {

    @Id(name = "收藏ID", from = IdSource.SNOWFLAKE)
    private String id;

    @StringField(name = "用户ID", notEmpty = true)
    private String userId;

    @StringField(name = "组件ID", notEmpty = true)
    private String viewId;

    @StringField(name = "收藏名称")
    private String name;

    @StringField(name = "收藏内容", length = ModddelField.TEXT)
    private String content;

    @Override
    public void runAfterRegister() {
        super.runAfterRegister();
        super.initStructure();
    }
}
