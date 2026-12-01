package kr.commata.economyhub.jobs;

import java.util.concurrent.atomic.AtomicLong;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.Plugin;

/**
 * 몹 처치 보상에는 VJobs 좌표 쿨타임(anti-exploit.block-cooldown-seconds)을 걸지 않습니다 (ECONOMY.md 5.1, 5.2).
 *
 * <p>VJobs 2.2.0 은 같은 칸 보상 쿨타임을 처치에도 적용해서, 좀비·크리퍼처럼 플레이어 앞 같은 칸에서 죽는 몹은
 * 10초에 한 마리만 보상을 받습니다(2026-12-01 인게임 재현). 처치에만 끄는 설정이 없어서, VJobs 보다 먼저 그 칸의
 * 쿨타임 기록을 지웁니다. 블록 캐기 쿨타임은 그대로 둡니다.
 *
 * <p>순서: EntityDeathEvent HIGHEST(여기, 기록 삭제) → VJobs MONITOR(ignoreCancelled, 보상 계산·tryPay).
 * 이벤트는 취소·수정하지 않습니다. 다른 플러그인이 죽음을 취소하면 VJobs 도 보상하지 않으므로 여기서도 건너뜁니다.
 */
public final class KillCooldownBypass implements Listener {

    private final VJobsHook hook;
    private final Plugin plugin;
    private final AtomicLong failures = new AtomicLong();
    private volatile boolean enabled;

    public KillCooldownBypass(Plugin plugin, VJobsHook hook, boolean enabled) {
        this.plugin = plugin;
        this.hook = hook;
        this.enabled = enabled;
    }

    public void configure(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean enabled() {
        return enabled;
    }

    /** 이번 기동에서 기록을 지우지 못한 횟수 (/economyhub status). */
    public long failures() {
        return failures.get();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        // VJobs 도 getKiller() 가 없으면 보상하지 않음
        if (!enabled || entity.getKiller() == null) {
            return;
        }
        if (!hook.clearPayoutCooldown(entity.getLocation()) && failures.getAndIncrement() == 0) {
            plugin.getLogger().warning("VJobs 좌표 쿨타임 기록을 지우지 못했습니다. 처치 보상이 10초 쿨타임에 걸릴 수 있습니다.");
        }
    }
}
