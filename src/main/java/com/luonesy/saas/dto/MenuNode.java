package com.luonesy.saas.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 前端菜单树节点。
 */
public record MenuNode(
        Long id,
        Long parentId,
        String name,
        String permCode,
        Integer type,
        String path,
        Integer sort,
        List<MenuNode> children
) {
    public static MenuNode of(Long id, Long parentId, String name, String permCode,
                              Integer type, String path, Integer sort) {
        return new MenuNode(id, parentId, name, permCode, type, path, sort, new ArrayList<>());
    }
}
