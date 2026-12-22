# Forgiving Void (1.8.9 Forge)

掉进虚空后从天上重新落下来，类似空岛保护；落地无摔落伤害。

基于 [BlayTheNinth/ForgivingVoid](https://github.com/TwelveIterations/ForgivingVoid) 的 MIT 开源代码（1.10.2 分支）适配到 **Minecraft 1.8.9 + Forge 11.15.1.2318**。原版 Forgiving Void 最早只支持 1.10.2，本仓库提供 1.8.9 可用版本。

## 安装

把 `ForgivingVoid-1.8.9-1.0.0.jar` 放进 `.minecraft/mods/`（或整合包对应版本隔离目录下的 `mods/`），启动一次游戏后会自动生成 `config/forgivingvoid.cfg`。无额外依赖，客户端与服务端均可安装（服务端生效）。

## 行为

- 玩家掉到 `triggerAtY`（默认 -32，早于原版虚空伤害阈值 -64）时，在原 X/Z 坐标上方 `fallingHeight`（默认 300）重新出现并自由落下。
- 救援落地时摔落伤害归零，不会"保护生效了却摔死"。
- 自动下马并解除骑乘关系，重置运动与摔落距离，同步服务端与客户端位置。
- 下界因存在 Y=127 基岩天花板，救援高度自动限制为 `min(fallingHeight, 120)`，避免卡在天花板上方。
- 保护状态带 30 秒超时与登出清理，避免落水/被传送导致标记残留。
- 支持主世界（维度 0）、下界（-1）、末地（1），可在配置中分别关闭。

## 配置项 `config/forgivingvoid.cfg`

| 键 | 默认值 | 说明 |
|---|---|---|
| `triggerAtY` | `-32` | 触发救援的 Y 坐标（-128 ~ 0） |
| `fallingHeight` | `300` | 重新出现的高度（256 ~ 1024） |
| `damageOnFall` | `0.0` | 救援落地摔落伤害；0 = 完全无伤 |
| `preventDeath` | `true` | 若调高伤害，仍保证不会因此死亡 |
| `triggerInOverworld` / `triggerInNether` / `triggerInEnd` | `true` | 各维度开关 |
| `enableDebugLog` | `false` | 改为 `true` 可在控制台看到每次救援日志 |

## 适配说明（1.8.9 与 1.10.2 的差异）

- 1.8.9 无 `@EventBusSubscriber`、`@Config`、`invulnerableDimensionChange`；改为 `MinecraftForge.EVENT_BUS.register(this)` + `Configuration` + `EntityPlayerMP.setPositionAndUpdate`。
- 1.8.9 的 `LivingFallEvent` 不可取消，不能调用 `setCanceled(true)`；通过将 `distance` 与 `damageMultiplier` 置零来消除伤害。
- 编译产物使用 1.8.9 生产环境 SRG 名称，与同期 Forge MOD 一致。

## 验证

- 按 PCL 实际启动参数运行：`Forge Mod Loader has successfully loaded 40 mods`，本 MOD 无异常。
- 字节码 124 处 Minecraft 引用逐条对照 1.8.9 官方 SRG 映射，0 处非法。
- JVM 内功能测试覆盖主世界救援、X/Z 保持、客户端同步、落地免伤、保护释放、下界高度限制、未知维度不触发，全部通过。

## 许可

MIT License，保留原作者 BlayTheNinth 版权声明，见 [LICENSE](LICENSE)。
