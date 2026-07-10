package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserTagDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamUserTagMapper extends BaseMapper<IamUserTagDO> {

    @Select("""
            SELECT t.*, d.category, d.tag_value, d.label, d.sort_order
              FROM iami_user_tag t
              JOIN iami_user_tag_dict d ON t.tag_id = d.id
             WHERE t.user_id = #{userId}
             ORDER BY d.category, d.sort_order
            """)
    List<IamUserTagWithDict> listWithDictByUserId(Long userId);

    @Delete("DELETE FROM iami_user_tag WHERE user_id = #{userId}")
    int deleteAllByUserId(Long userId);

    class IamUserTagWithDict {
        private Long id;
        private Long userId;
        private Integer tagId;
        private String category;
        private String tagValue;
        private String label;
        private Integer sortOrder;
        // getters/setters
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public Integer getTagId() { return tagId; }
        public void setTagId(Integer tagId) { this.tagId = tagId; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getTagValue() { return tagValue; }
        public void setTagValue(String tagValue) { this.tagValue = tagValue; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    }
}