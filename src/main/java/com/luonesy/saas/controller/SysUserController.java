package com.luonesy.saas.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.luonesy.saas.cache.TenantCacheService;
import com.luonesy.saas.entity.SysDept;
import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.mapper.SysDeptMapper;
import com.luonesy.saas.security.LoginUser;
import com.luonesy.saas.security.LoginUserHolder;
import com.luonesy.saas.security.RequirePerm;
import com.luonesy.saas.service.SysUserService;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

@RestController
@RequestMapping("/users")
public class SysUserController {

    private final SysUserService userService;
    private final SysDeptMapper deptMapper;
    private final TenantCacheService cacheService;

    public SysUserController(SysUserService userService, SysDeptMapper deptMapper,
                             TenantCacheService cacheService) {
        this.userService = userService;
        this.deptMapper = deptMapper;
        this.cacheService = cacheService;
    }

    /**
     * 两层过滤：
     * 第一层 tenant_id 由插件自动拼，跨租户绝对看不到；
     * 第二层在这里按角色的 dataScope 限制部门范围。
     */
    @GetMapping
    @RequirePerm("user:list")
    public List<SysUser> list() {
        LoginUser current = LoginUserHolder.get();
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();

        switch (current.getDataScope()) {
            case 1 -> {
                // 全部数据
            }
            case 2 -> wrapper.eq(SysUser::getDeptId, current.getDeptId());
            case 3 -> {
                List<Long> deptIds = selfAndChildDeptIds(current.getDeptId());
                if (deptIds.isEmpty()) {
                    wrapper.eq(SysUser::getId, -1L);
                } else {
                    wrapper.in(SysUser::getDeptId, deptIds);
                }
            }
            default -> wrapper.eq(SysUser::getId, current.getUserId());
        }
        return userService.list(wrapper);
    }

    @GetMapping("/{id}")
    @RequirePerm("user:list")
    public SysUser getById(@PathVariable Long id) {
        return cacheService.getOrLoad("user", id, SysUser.class,
                () -> userService.getById(id), Duration.ofMinutes(10));
    }

    @PostMapping
    @RequirePerm("user:add")
    public boolean add(@RequestBody SysUser user) {
        return userService.save(user);
    }

    @PutMapping
    @RequirePerm("user:add")
    public boolean update(@RequestBody SysUser user) {
        boolean ok = userService.updateById(user);
        cacheService.evict("user", user.getId());
        return ok;
    }

    @DeleteMapping("/{id}")
    @RequirePerm("user:delete")
    public boolean delete(@PathVariable Long id) {
        boolean ok = userService.removeById(id);
        cacheService.evict("user", id);
        return ok;
    }

    /** 广度优先收集本部门及所有下级部门 */
    private List<Long> selfAndChildDeptIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        List<Long> result = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(deptId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            result.add(current);
            deptMapper.selectList(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, current))
                    .forEach(dept -> queue.add(dept.getId()));
        }
        return result;
    }
}
