package com.luonesy.saas.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_menu")
public class SysMenu {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

    private String name;

    /** 权限标识，如 user:list；目录节点为 null */
    private String permCode;

    /** 1目录 2菜单 3按钮 */
    private Integer type;

    private String path;

    private Integer sort;
}
