package com.luonesy.saas;

import com.luonesy.saas.entity.SysUser;
import com.luonesy.saas.mapper.SysUserMapper;
import com.luonesy.saas.tenant.TenantContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

/**
 * 阶段2 验收：验证租户插件自动拼接 tenant_id 条件。
 */
@SpringBootTest
class TenantIsolationTest {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Test
    void testTenantIsolation() {
        // 1. 两个租户各插一条同名用户，验证联合唯一索引 + 自动补 tenant_id
        String suffix = String.valueOf(System.currentTimeMillis());
        for (long tid = 1L; tid <= 2L; tid++) {
            TenantContext.setTenantId(tid);
            SysUser u = new SysUser();
            u.setUsername("same_" + suffix);
            u.setPassword("123456");
            u.setNickname("租户" + tid + "的用户");
            sysUserMapper.insert(u);
            System.out.println(">>> 租户 " + tid + " 插入完成，回填 id=" + u.getId() + "，实体 tenantId=" + u.getTenantId());
        }

        // 2. 分别查询，代码里不写任何 where 条件
        for (long tid = 1L; tid <= 2L; tid++) {
            TenantContext.setTenantId(tid);
            List<SysUser> list = sysUserMapper.selectList(null);
            System.out.println("=== 租户 " + tid + " 查到 " + list.size() + " 条 ===");
            list.forEach(u -> System.out.println("    id=" + u.getId()
                    + " username=" + u.getUsername()
                    + " tenant_id=" + u.getTenantId()));
        }

        // 3. 断言：租户1查不到租户2的数据
        TenantContext.setTenantId(1L);
        List<SysUser> tenant1List = sysUserMapper.selectList(null);
        Assertions.assertTrue(tenant1List.stream().allMatch(u -> u.getTenantId() == 1L),
                "租户1查到了其他租户的数据");

        TenantContext.setTenantId(2L);
        List<SysUser> tenant2List = sysUserMapper.selectList(null);
        Assertions.assertTrue(tenant2List.stream().allMatch(u -> u.getTenantId() == 2L),
                "租户2查到了其他租户的数据");

        // 4. 清理上下文（生产代码里必须放 finally）
        TenantContext.clear();
    }
}
