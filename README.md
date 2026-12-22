<h1 align="center">TenkeiTech</h1>

<p align="center"><em>面向 GTNH 的 ME 自动化扩展与多功能工具</em></p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.7.10-62B47A" alt="Minecraft 1.7.10">
  <img src="https://img.shields.io/badge/GTNH-2.9.0-3F51B5" alt="GTNH 2.9.0">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0--only-blue" alt="License: GPL-3.0-only"></a>
</p>

<p align="center"><a href="#简体中文">简体中文</a> · <a href="#english">English</a></p>

## 简体中文

TenkeiTech 是面向 **GregTech: New Horizons** 的附属模组。它添加大容量样板输入总成、自动模板总线、
无线 ME 网络、谐振样板和无用之杖，让大量配方的管理、机器供料和日常采集建造更方便。

[方块与机器](#blocks) · [工具与物品](#items) · [性能优化](#optimizations) · [安装与配置](#installation)

> TenkeiTech 是玩家制作的非官方 GTNH 附属模组，不属于 GT New Horizons 官方项目。

<a id="blocks"></a>

### 方块与机器

| 新增方块 | 主要用途 |
| --- | --- |
| ME 超级样板总成 | 集中存放处理样板，为多方块提供物品与流体输入 |
| ME 超级样板总成镜像 | 让另一台机器使用已绑定总成的输入 |
| ME GT完全接管中枢 | 专用组装机输入，自动展开缺失的中间配方并返还真实产物 |
| ME GT半接管中枢 | 与其他输入仓共存，从 NEI 下单并自动展开缺失的组装机子配方 |
| 固定模板自动 ME 输入总线 | 根据形状或模具自动提供挤压、流体固化配方 |
| 固定模板自动 ME 输入总线镜像 | 与已绑定的模板总线共享材料 |
| 线缆机模板输入总线 | 自动提供七种电路对应的导线加工配方 |
| 卷板机模板输入总线 | 自动提供七种电路对应的板材、箔加工配方 |
| 无线 ME 网络核心 | 将 GT ME 仓室无线接入主 ME 网络 |
| 无线 ME 网络收藏器 | 选择常用网络，方便批量绑定仓室 |
| 更好的ME请求器 | 自动合成常用物品与流体，维持所需库存 |

#### ME 超级样板总成

面向拥有大量加工配方的 GT 多方块。一台总成提供 **162 个独立样板槽**，分三页显示，也能在 AE 接口终端中集中管理。

- 支持物品、流体及混合处理样板，各槽材料独立存放。
- 支持样板独立编程电路，普通处理样板可批量写入或清除电路；电路不参与消耗。
- 中键点击样板槽可设置催化剂。使用带自动催化剂标记的样板时，缺少的物品催化剂可从 ME 获取；有合成配方时可自动追加合成并安装。
- 提供 **8 个共享物品补货槽和 8 个共享流体补货槽**，可设置目标数量、定时补货和配方启动时补货。
  共享材料供全部样板使用，也可在未安装样板时按机器当前配方供料。
- 保留手动物品槽、共享电路和共享流体催化剂。流体催化剂不提供可消耗流体，实际用料请放入供料槽。
- 支持智能倍增发料与大数量输入缓存，无需手动放大编码样板中的数量。
- 安装 **Wildcard Pattern** 后可使用通配样板。
- 支持按样板类别切换适用的多模式机器，详见[多模式机器自动切换](#machine-modes)。

多方块仍需另配物品／流体输出部件。共享补货会实际提取 ME 中的材料，设置超大目标量会影响性能。

**配套镜像**：使用数据棒绑定总成，让镜像所在机器共享主机输入；使用螺丝刀切换配方读取顺序。
镜像与主机共用材料和样板。

**鸿蒙之眼**：可额外安装一个超级样板总成或有效镜像，但仍需保留原本的一个普通物品输入总线和两个普通流体输入仓。

#### ME GT接管中枢

**WIP：开发中，暂未开放合成配方。**

安装在接受双输入仓的组装机多方块中并连接 ME。在同网 ME 合成终端中，按住 **Ctrl 点击 NEI 配方覆盖**打开合成计划，点击“开始”下单。
每次下单一份原始配方产量，队列最多 32 项，材料由 AE 收集。两种中枢为独立机器，接入有效 ME 网络即可使用，不设启停开关。产物通过机器原生输出总线输出，需使用 ME 输出总线或配置回 ME 的路径，回网后由 AE 推进订单。中枢 UI 显示状态和队列；结构冲突原因直接显示在机器控制器中。

- **完全接管**：结构中只能有一个，不能同时安装其他物品、流体或双输入仓；成型空闲后固定为组装机模式。优先使用 ME 现货和既有子样板，缺少时自动展开组装机子配方；子步骤按机器自身并行能力分轮加工。下单前及点击“开始”时检查整棵配方树的电压、非消耗催化剂和单次输出空间；未安装输出总线或空间不足会阻止下单，维护不足仅聊天警告。
- **半接管**：可与其他输入仓和超级样板总成共存，不独占机器、不永久锁模式，仅在原批次结束后的空闲边界切至组装机。与完全接管一样自动递归展开缺少样板与现货的组装机中间材料，顶层一份、子配方按机器并行能力分轮加工，并执行相同的下单体检。
- **催化剂**：两种中枢均在点击“开始”时，从 ME 预扣整棵配方树的非消耗催化剂，每种仅暂存 1 个／1 mB，最多 64 种；每步只使用自身配方所需的种类，整单完成或取消后归还，拆机时退回或掉落。提交失败自动退还，断网或满网时保留余量重试。编程电路无需库存。
- **同网路由**：唯一在线的完全接管中枢优先，其故障会直接报出；没有在线的完全接管时，才使用唯一在线的半接管。多个在线的完全接管会产生冲突，需断开或拆除多余中枢。

下单或点击“开始”失败时，居中弹窗显示具体原因；停机原因为空时显示“机器已异常停机，请修复并重新开启工作。”。确认后返回原终端、NEI 配方页或合成计划。

仍需满足原机器结构、能源和维护要求，并保留结构要求的输出部件。中途停机遵循 GT 原生损失规则，不补发尚未完成的产物。
首版支持确定性单物品输出组装机配方；采用独立处理逻辑的附属控制器需另行适配。

#### 固定模板与固定电路输入总线

适合集中处理大量材料的挤压、固化、拉丝和卷板配方。总线会自动向 ME 提供适用的加工配方，
不需要为每种材料单独编码样板，也不需要由 ME 提供形状、模具或编程电路。

| 总线 | 模板／电路 | 提供的配方 |
| --- | --- | --- |
| 固定模板自动 ME 输入总线 | 挤压器形状或流体固化模具 | 锭的挤压加工，或对应材料的流体固化 |
| 线缆机模板输入总线 | 1、2、3、4、8、12、16 | 单倍、双倍、细、四倍、八倍、十二倍、十六倍导线 |
| 卷板机模板输入总线 | 1、2、3、4、5、9、10 | 板、双重板、三重板、四重板、五重板、致密板、箔 |

- **绑定模板**：将固定模板总线与形状或模具无序合成，模板不会消耗；放置后可手持模板潜行右键重新绑定。
- **选择配方**：打开 GUI 可按产物名称搜索，逐项、按电压层或整页启用／禁用。批量操作仍包含被搜索隐藏的配方。
- **配方锁**：退回材料按钮左侧可切换锁定；红色闭锁时仅可预览配方，绿色开锁后可继续启用／禁用。
- **电路分页**：线缆机和卷板机各有七页独立设置与供料，所有已启用页面同时向 ME 提供配方。
- **自动适配**：按机器扫描器最大能源输入的电压等级筛选，支持双能源仓升压；成型机器无能源仓时显示特殊模式，不限制配方电压。适用的多模式机器可自动切换，缺少对应模式时会提示并停用相关配方。
- **退回材料**：界面提供手动退回按钮；更换模板或修改配方开关前，会先将相关材料退回 ME，未退完则保持原设置。

总线主要覆盖同一种材料的一进一出加工，例如铜锭加工为铜导线；跨材料转换和不符合要求的配方不会自动加入。
有效模板与绑定配方可在 NEI 中查看。

**配套镜像**：用数据棒绑定同维度、已加载的模板总线，右键镜像打开主机设置。
镜像共享主机材料，可配合其他控制器使用。

#### 无线 ME 网络核心与收藏器

用无线连接代替分散机器之间的长距离布线，适用于支持 ME 的 GT 仓室。

1. 将核心正面接入主 ME 网络，右键打开界面并设置网络名称。
2. 打开收藏器，选择自己或 ServerUtilities 队伍可访问的网络作为当前收藏。
3. 潜行放置 GT ME 仓室即可自动绑定；已有仓室也可通过 GUI 左侧无线按钮选择网络或断开连接。

- 无线绑定无需数据棒，网络所有者及其队员可以绑定、解绑和收藏；只有所有者能改名。
- 无线仓室及经其连接的设备不占用核心侧频道，普通有线设备仍遵循 AE2 的频道规则。
- 支持跨维度连接，由配置控制。**核心与目标都必须保持加载**，本模组不会主动加载区块。
- 每个核心默认最多绑定 **1024 台设备**，可在配置中调整。
- 安装 Waila 时，可直接查看核心、收藏器和已绑定仓室的网络信息。

#### ME网络复制工具

手持工具**左键已绑定无线网络的 GT ME 仓室**复制网络，再**右键目标仓室**粘贴，可连续配置多个仓室。
需要新旧核心均保持加载，并具有两个网络的使用权限。
工具放入合成栏，可通过无序合成清空保存的配置。
AE 内存卡与无线 ME 网络核心无序合成获取，仅消耗内存卡，核心保留。

#### 更好的ME请求器

把常用物品与流体加入补货清单，库存不足时自动发起合成，省去反复到终端手动下单。
每种材料可独立设置目标库存、单次合成数量和检查间隔。一台默认管理 **256 项**，可在配置中提高至 **1024 项**。

- **批量备货**：库存低于目标时，按设定数量合成一整批。例如目标 1000、每批 256，即使只差 10 个也会请求 256 个，因此库存可能超过目标。
- **快速配置**：支持名称搜索、网格与长列表切换，可从 NEI 物品栏或书签拖入材料。数量支持 `1.5k` 等简写，间隔支持 `1m30s`；流体数量以 mB 计。
- **按需启停**：左键编辑条目，右键启用或停用，也可点击三角按钮立即检查库存。停用、删除或更换材料会取消该项当前任务。
- **CPU 优先选择**：默认优先使用设为“仅来自非玩家”的合成 CPU，没有合适的专用 CPU 时再使用“允许全部”的 CPU；可在配置中关闭此优先规则。
- **查看工作状态**：界面显示当前库存、目标数量和任务状态，方便检查补货情况；Waila 也可查看 CPU 占用、任务及网络状态。
- **搬移保留设置**：拆除后重新放置即可恢复补货清单，无需逐项重设；拆除时会取消原有任务。

**获取方式**：与 AE2FC 原版 ME 请求器 **1:1 双向无序合成**，转换会清空配置。
编辑时选入没有合成样板的材料会清空材料槽，继续确认将删除该项设置；取消编辑可保留原设置。

<a id="items"></a>

### 工具与物品

#### 阻挡过滤卡

让 ME 接口与二合一接口在阻挡模式下忽略指定的物品与流体。
在元件工作台配置过滤内容，提供精确 NBT 和忽略 NBT 两种版本，可独立使用。

#### 自动抽取卡

让 ME 接口与二合一接口自动从相邻库存回收样板产物，并在全部产物经当前接口返网后解锁。
普通接口仅处理物品，二合一接口同时支持物品与流体；支持设置抽取面、智能阻挡及谐振样板。

#### 谐振样板与谐振绑定卡

谐振样板让 **ME 接口按输入槽远程发送材料**。一份配方中的物品和流体可以分别送往不同机器或不同侧面，
适合多点供料及需要分开输入的加工流程。

**谐振样板的用法：**

1. 将普通、终极或 AE2FC 流体编码的**处理样板**与末影珍珠无序合成。
2. 手持样板，潜行滚轮选择输入槽，右键目标方块绑定位置和侧面。每个非空输入都需要绑定。
3. 将样板放入原版 ME 接口或 AE2FC 流体 ME 接口，方块与面板形态均可使用，然后正常从 ME 下单。

再次点击同一侧面可解绑；潜行右键空气可清除当前槽位的绑定。按住 Shift 查看样板时，会按槽显示材料数量及绑定目标。
**产物需要通过现有输出设施送回 ME，谐振样板不会自动回收。**
可搭配自动抽取卡，从当前接口相邻输出库存回收；卡不会访问远程绑定位置。

将谐振样板单独合成可还原原编码样板。也可放入样板终端编辑，但重新编码保存会移除谐振绑定；未保存直接取出则保留。

**谐振绑定卡**：用 AE 内存卡与末影珍珠无序合成，适合给多张样板复用一组目标。
潜行滚轮选槽，潜行右键切换物品／流体模式，右键方块绑定；与处理样板或谐振样板合成后，按两类输入各自顺序复制目标。
卡不会消耗，未设置的位置保留样板原有绑定。

不支持合成样板或替代输入。阻挡模式下，同一目标的多个流体输入须为同种流体、同一侧面。

<details>
<summary>谐振样板容量限制</summary>

输入、输出各最多 127 槽；每个物品输入最多 1024 件且不超过 16 个正常堆叠，每个流体输入最多 2,147,483,647 mB。

</details>

#### ME 样板总成复制工具与剪切工具

| 工具 | 潜行右键总成 | 右键目标总成 |
| --- | --- | --- |
| 复制工具 | 复制样板与自定义名称 | 粘贴样板，每张消耗一张空白样板，可重复使用 |
| 剪切工具 | 取走样板、催化剂及相关配置 | 将已存配置迁入空总成，成功后工具清空 |

复制不复制催化剂或材料。剪切前会先退回输入材料，退回失败时不会移走配置。

#### 更好的机器投影仪

基于多方块机器全息投影仪，提供建造、按信道替换和按投影范围拆除三种模式。物品不可堆叠，界面中的“堆叠次数”用于模拟原版堆叠数量；图标保留原版蓝色轮廓，白色高光循环变色。

- 右键控制器显示投影，潜行右键执行当前模式；右键空气打开设置。
- 替换仅处理已明确设置的等级信道；替换、拆除均保留控制器和舱室。
- 拆除只回收对应位置的有效结构方块，信道位置接受各有效等级，保留范围内的无关方块。
- 默认 **25 方块／轮、300 毫秒冷却**，每轮方块数最高可设为 **256**；右上角扳手可修改，并可勾选“跳过缺少方块”继续建造；默认关闭，独立于原投影仪配置。
- 潜行右键空气配置原生存储供应器与物品提取器；兼容的 AE 来源可用于取料和回料，剩余物品退回背包或掉落。

与原版多方块机器全息投影仪可通过单物品无序配方 **1:1 双向转换**，转换产出全新配置。替换和拆除要求控制器使用 GT 的标准结构投影接口。

#### 无用之杖（Useless Tools）

集采集、建筑、战斗和辅助功能于一体的工具。具有无限耐久、快速采集、**114514 攻击力**和主手 **+8 格触及距离**，
可切换精准采集 X／时运 X，并常驻抢夺 X。默认在尚未领取的玩家登录时赠送一把，服务器可以关闭赠送。
自带灵魂绑定，死亡复活后仍保留在身上，无需附魔。

手持时按 **G** 打开设置，功能按类别排列，悬停按钮可查看简短说明。

| 类别 | 可以做什么 |
| --- | --- |
| 采集 | 普通／增强连锁、大小矿石混合连锁、调节半径与数量、防误挖、基岩移除 |
| 农务 | 自动收获周围成熟作物，可选支持 Crops NH 作物架；剪刀剪切与锄头耕地 |
| 收集 | 采集与击杀掉落收入背包，或优先存入绑定的 ME 网络；收取对应击杀经验 |
| 建筑 | 平面扩建、天使放置、平面破坏、预览与撤回；建造可优先使用 ME 材料 |
| 战斗 | 强制击杀、范围攻击、斩首和生物捕捉；捕捉以刷怪蛋形式获得支持的生物 |
| 辅助 | 携带飞行、持续药效、玩家保护、高级隐身、Ender IO 传送与时间加速 |

##### 采集与收集

- 按住连锁键挖掘，增强连锁的半径和最大数量可在 G 界面调整；可将对应 GT 大、小矿石一起连锁。
- 开启自动收菜并手持工具后，每秒收获周围 **16×16×3** 范围内支持的成熟作物；保护模式下暂停。
  支持Thaumic Bases 的作物；开启“支持作物架”后也可采收 Crops NH 作物，保留原株和架子。
- 潜行右键 AE 无线访问点绑定网络，再次点击同一访问点取消绑定。开启 AE 优先后，掉落先存入 ME，剩余再收入背包或掉落。

##### 三种建筑核心

| 核心 | 操作与效果 |
| --- | --- |
| 建造 | 右键扩建相连的同类表面，单次最多 1024 块；副手可指定建材 |
| 天使 | 使用副手建材，空气右键在前方放一块；点击方块可向背面搜索最多 16 格放置 |
| 破坏 | 移除点击平面上的相连同类方块，单次最多 81 块，不产生采集掉落 |

开启建筑功能后，按住撤回键并右键最近操作范围或附近位置可撤回，默认保留最近 **3 次**，退出世界会清空历史。
建造核心开启“AE 接入模式”时优先从绑定 ME 取材，不足再使用背包和副手，撤回时优先返还原 ME 网络。
建造与天使核心可放置背包或副手中的 GT 机器物品，建造核心也可从绑定 ME 取材；不会复制已放置机器的库存或配置。
**GT 机器放置不支持撤回，破坏核心不能拆除机器**。其他特殊方块的可用范围以预览为准。

##### 战斗与辅助

- 范围攻击最大 **27×27**，上下各 3 格；强制击杀与追加范围攻击会排除玩家及已识别友方。
- 斩首为支持的骷髅、凋灵骷髅、僵尸和苦力怕额外掉落头颅；生物捕捉不保留原生物的装备、名称等数据。
- 携带即可获得飞行及配置的持续药效，双击跳跃起飞；飞行速度提供 **0.5×、1×、2×、4×、6×** 五档。
  G 界面的“飞行速度覆盖”默认开启，优先使用工具速度并加快松键减速；关闭后优先使用其他装备的飞行加速。
- 玩家保护可阻止伤害并清除负面药效；高级隐身隐藏玩家及装备，并避免由自己触发自然刷怪或原版刷怪笼。
  特殊 Boss 和自定义 AI 的效果取决于兼容情况。
- 开启“扭曲抑制”后，携带工具可阻止神秘时代 4（含 WarpTheory）的扭曲事件，并以专属聊天提示代替。
- 开启传送后，使用 Ender IO **传送权杖**的操作与距离设置，最后判定传送。建筑、撤回、时间加速或其他交互接管点击后不会传送。

##### 时间加速

在 G 界面打开时间加速设置，选择倍率与持续方式，再潜行右键目标应用。支持适用机器和随机刻方块，
默认倍率档位最高为 **1024**，可由服务器配置。
潜行右键优先绑定 AE 访问点，其次执行当前 GT 扳手／剪线钳；这些操作接管后不再应用加速或传送。

- 持续方式分为 **30 秒、永久动态降频、永久无休眠降频**；动态降频可在识别到机器空闲时降低加速频率。
- 执行方式可选普通模式或 GT 模式：普通模式完整加速运行并正常耗能，GT 模式针对 GT 机器推进进度。
- 目标显示倍率与剩余时间；永久目标可在“放置历史”中查看和清理，保存后可跨重启保留。
- 开启时间加速时，Ctrl+Shift+右键取消自己设置的目标加速；目标被破坏后自动清除加速。
- 改动设置后需重新应用到目标；关闭总开关会结束自己的全部加速。倍率不保证产出等比例提高，高倍率会增加服务器负担。

##### 样板辅助设置

手持按 G，在 TenkeiTech 分类打开“NEE 配方写入设置”，可调整保留编程电路、记录零数量催化剂、
凝聚态替换为原材料流体和过滤切割流体。首次携带会提示用法，终端处理样板页的 **TT** 按钮可查看状态并覆盖显示设置，关闭后恢复原界面。
可在模组配置的“万用工具 → Tools”中关闭“显示样板终端 TT 按钮”，仅隐藏本客户端的入口，仍可按 G 调整工具设置。
放在主背包或快捷栏即可生效，仅影响之后写入的配方；与其他配方辅助冲突时可关闭相应选项，多把杖需分别设置。
原材料流体用于凝聚态装配调试机；过滤切割流体后，机器仍需正常供液。

##### 常用默认按键

| 按键 | 用途 |
| --- | --- |
| G | 手持无用之杖时打开设置 |
| 按住 ~ | 连锁挖掘 |
| R | 开启相应功能后，移除准星指向的原版基岩 |
| Ctrl + 右键 | 开启建筑功能后撤回最近操作 |
| Ctrl + Shift + 右键 | 开启时间加速后取消目标加速 |
| V / Shift + V | 提高／降低飞行速度 |
| 潜行 + 滚轮 | 开启时间加速并手持工具时切换加速倍率 |

可在 Minecraft 控制设置中调整已注册的快捷键。GT 工具优先于建筑和撤回；需要后两项时，请关闭工具模式或选择工具未接管的目标。

服务器可限制无用之杖的功能，被禁用的选项会灰显并提示“已禁用”。

<a id="patterns"></a>
<a id="optimizations"></a>

### 性能优化

[从终端上传样板](#pattern-upload) · [多模式机器自动切换](#machine-modes) · [任务跳过](#quest-skipping-cn)

<a id="pattern-upload"></a>

#### 从终端上传样板

在 AE 样板终端完成编码后，点击上传按钮，直接将样板安装到目标接口。

- 最多列出 512 个接口名称分组，支持按名称或配方类别搜索、分页与右键置顶。
- **Ctrl + U** 打开映射设置，把常用配方类别关联到指定接口。
- 开启自动上传后，点击上传按钮可直接发送到唯一匹配的目标；有多个匹配时手动选择。
- **Shift + 点击上传按钮**可撤回最近一次上传；若目标发生变化或材料无法退回，撤回不会执行。
- 目标已有相同样板时，可将重复样板对应的空白样板退回 ME。

上传需要可用的 ME 网络、操作权限和兼容的空样板槽。搜索或修改映射本身不会上传样板。

<a id="machine-modes"></a>

#### 多模式机器自动切换

让支持多种加工模式的机器按配方自动切换，减少手动操作：

- **超级样板总成及镜像**：从 NEE 转移 GT 配方后编码样板，即可按样板类别分批加工；悬停样板可查看类别。
- **固定模板与固定电路总线**：按形状、模具或电路类别选择模式，无需额外编码样板。

机器必须具备对应模式。更换配方类别或使用没有类别的旧样板时，请重新从 NEE 转移并编码；只改材料不会更新类别。
此功能不会恢复机器停机后已丢失的加工进度。

<a id="quest-skipping-cn"></a>

#### 任务跳过

在任务右键菜单中选择 **其他 → 跳过任务**，确认后完成任务并**放弃该任务奖励**。跳过的任务显示为深绿色。

仅支持已解锁、未完成且不消耗物品、流体或经验的部分任务，重复与全局任务除外。需要服务器允许并安装 BetterQuesting。

<a id="installation"></a>

### 安装与配置

当前适配 **Minecraft 1.7.10 / GTNH 2.9.0**，需要以下组件：

| 必需组件 | 版本 |
| --- | --- |
| GT5-Unofficial | 5.09.54.265 |
| Applied Energistics 2 | rv3-beta-1095-GTNH |
| AE2 Fluid Crafting | 1.5.116-gtnh |
| ServerUtilities | 2.4.22 |

1. 将普通玩家用 JAR 放入 GTNH 实例的 mods 文件夹，移除旧版本；不要安装带 -dev 或 -sources 的开发产物。
2. 联机时，客户端与服务器安装相同版本，并保持依赖一致。
3. 在 NEI 中查看本模组物品、已注册配方与有效模板变体。

| 可选联动 | 提供的功能 |
| --- | --- |
| NotEnoughEnergistics（NEE） | 配方转移、样板类别识别与无用之杖的样板辅助设置 |
| NotEnoughCharacters | 模板总线、样板上传／映射及请求器搜索支持全拼、首字母与混合输入 |
| Wildcard Pattern | 超级样板总成的通配样板支持 |
| Backhand | 无用之杖的副手建材选择及副手远距放置兼容 |
| Crops NH | 无用之杖自动收获作物架 |
| Ender IO | 无用之杖的传送功能 |
| Waila | 机器库存及无线网络信息显示 |
| BetterQuesting ≥ 3.8.92 | 跳过任务，放弃对应奖励 |

通过 **Mods → TenkeiTech → Config** 调整样板上传、无线网络、更好的ME请求器和无用工具设置；联机以服务器配置为准。
样板上传总开关修改后需要重启。机器 ID 如需避让冲突，应在首次创建世界前修改 config/TenkeiTech.cfg，已有世界不应随意改动。
更好的ME请求器可调整条目上限、CPU 优先选择和任务限制；单人保存后生效，联机须修改服务器配置并重启。

**服主注意**：在配置中禁用时间加速会清除本存档所有玩家的永久加速目标，重新启用不会恢复。

### 社区项目与致谢

本模组自身的问题请反馈到本项目，并附上模组版本、相关机器或操作步骤；崩溃时附上日志。

感谢 GT New Horizons、GregTech、AE2 及相关模组提供的基础功能。
同时感谢以下项目及其作者：

- [**GTLAdditions**](https://github.com/Dragonators/GTLAdditions)：ME 超级样板总成的功能参考来源。
- [**GTLCore**](https://github.com/GNSW/GTLCore)：无线 ME 网络核心与无线 ME 网络收藏器的功能参考来源。
- [**ExtendedAE_Plus**](https://github.com/GaLicn/ExtendedAE_Plus)：从终端上传样板的功能移植自该项目。
- [**AE2-Crystal-Science**](https://github.com/ExtremelyFrozen/AE2-Crystal-Science)：谐振样板移植自该项目。
- [**UselessMod**](https://github.com/SorrowMist/UselessMod)：无用之杖移植自该项目。
- [**ConstructionWand**](https://github.com/Theta-Dev/ConstructionWand)：无用之杖的建筑功能参考了该项目。
- [**AE2-PowerTools**](https://github.com/Aedial/AE2-PowerTools)：更好的ME请求器的功能移植与界面素材来源。

除另有标注外，本项目原创代码与原创资源采用 [GNU GPL v3.0（仅限第 3 版）](LICENSE)。保留原有 LGPL 与 MIT 文件许可及第三方版权信息，详见 [第三方声明](THIRD_PARTY_NOTICES.md)。

---

## English

**TenkeiTech** is an addon for **GregTech: New Horizons**. It adds large pattern buffers, automatic template input buses,
wireless ME connections, remote ingredient routing, and a versatile tool for mining, building and everyday utility.

[Blocks and Machines](#blocks-and-machines) · [Items and Tools](#items-and-tools) · [Performance Optimizations](#performance-optimizations) · [Installation and Configuration](#installation-and-configuration)

This is an unofficial community addon, not an official GTNH project.

### Blocks and Machines

| Block | Purpose |
| --- | --- |
| ME Super Pattern Buffer | Stores processing patterns and supplies multiblocks with items and fluids |
| ME Super Pattern Buffer Proxy | Shares a linked buffer's inputs with another machine |
| ME GT Full Takeover Hub | Dedicated assembler input with missing intermediate recipes and real output delivery |
| ME GT Partial Takeover Hub | Expands missing assembler intermediates while coexisting with other inputs |
| Auto Template ME Input Bus | Provides Extruder or Fluid Solidifier recipes from a bound shape or mold |
| Auto Template ME Input Bus Mirror | Shares materials from a linked template bus |
| Wiremill Template ME Input Bus | Provides wire recipes for seven circuit settings |
| Bender Template ME Input Bus | Provides plate and foil recipes for seven circuit settings |
| Wireless ME Network Core | Connects GT ME hatches to the main network wirelessly |
| Wireless ME Network Bookmark | Selects a favorite network for convenient hatch binding |
| Better ME Requester | Keeps items and fluids stocked through automatic crafting |

#### ME GT Takeover Hub

**WIP: In development; crafting recipes are currently unavailable.**

Install in an assembler multiblock that accepts dual-input hatches and connect it to ME. From a crafting terminal on the same network, **Ctrl-click the NEI recipe overlay** to review the crafting plan, then click Start. Each request targets one original recipe yield; up to 32 orders can be queued. AE gathers ingredients. The full and partial hubs are separate machines, ready for use on an active ME network without an enable/disable switch. Outputs use the machine's native output buses. Install ME output buses or provide a return path to ME so AE can advance the order. The hub UI shows status and queued orders; structural conflicts appear in the machine controller.

The **full hub** must be the structure's only input hatch or bus and locks the formed machine to assembler mode. Both hubs use existing stock and child patterns first, recursively expand missing assembler intermediates, and process child batches in rounds bounded by the machine's native parallel limit, with one top-level craft. Voltage, reusable catalysts and space for one yield of every recipe are checked before planning and again on Start. Missing output buses or insufficient space block ordering; maintenance issues only produce a chat warning. The **partial hub** coexists with other inputs and Super Pattern Buffers without reserving the machine or permanently locking modes. It switches to assembler mode only at an idle boundary after the current batch.

On Start, both hubs reserve reusable catalysts for the entire recipe tree from ME: one item or 1 mB per type, up to 64 types. Each step uses only its own recipe's catalysts. They return when the order completes or is cancelled; breaking the hub returns or drops them. Failed submissions return reservations, retaining any remainder for retry if ME is full or offline. Integrated circuits need no stock.

Original structure, power, maintenance and structural output requirements apply. GT interruptions do not refund consumed ingredients or create unfinished outputs. This first version supports deterministic single-item-output assembler recipes; controllers with custom processing paths require separate adaptation.
The unique online full hub takes routing priority and reports its faults directly. Only when no full hub is online does routing fall back to a unique online partial hub. Disconnect or remove excess full hubs to resolve network conflicts.
Order and Start failures show the specific reason in a centered notice. An empty shutdown reason falls back to “Machine shut down. Repair and re-enable the controller.” Dismiss it to return to the terminal, NEI recipe page or crafting plan.

#### ME Super Pattern Buffer

A large processing-pattern input for GT multiblocks, with **162 independent slots** across three pages and access through the AE Interface Terminal.

- Supports item, fluid and mixed processing patterns, with separate materials for each slot.
- Supports individual programmed circuits and bulk circuit editing for regular processing patterns; circuits are not consumed.
- Middle-click a slot to configure catalysts. Patterns with automatic catalyst markers can obtain missing item catalysts from ME,
  or craft and install them when a recipe is available.
- **Eight item and eight fluid refill slots** keep shared stock topped up on a timer or when a recipe starts.
  Shared materials can also feed the machine's current recipe without an installed pattern.
- Includes manual item slots, a shared circuit and shared fluid catalysts. Catalyst tanks do not supply consumable fluid.
- Batches pattern deliveries automatically and supports large input amounts without manually multiplying encoded recipes.
- Supports wildcard patterns with **Wildcard Pattern** installed.
- Switches suitable machines by recipe category; see [Automatic Machine Mode Switching](#automatic-machine-mode-switching).

The multiblock still needs output buses or hatches. Refills take real materials from ME; excessively large stock targets affect performance.

**Proxy:** bind with a data stick to share the host's inputs. A screwdriver changes recipe order. Materials and patterns are shared with the host.

**Eye of Harmony:** one buffer or valid proxy can be added alongside the required standard item input bus and two standard fluid input hatches.

#### Template Input Buses

These buses provide suitable processing recipes to ME automatically, without encoding every material separately.
ME supplies the ingredients; shapes, molds and circuits do not need to be supplied by the network.

| Bus | Template or circuits | Recipes |
| --- | --- | --- |
| Auto Template | Extruder shape or Fluid Solidifier mold | Ingot extrusion or matching fluid solidification |
| Wiremill | 1, 2, 3, 4, 8, 12, 16 | 1x, 2x, fine, 4x, 8x, 12x, 16x wire |
| Bender | 1, 2, 3, 4, 5, 9, 10 | Plate, double/triple/quadruple/quintuple/dense plate, foil |

Craft a template bus with a shape or mold to bind it without consuming the template. Sneak-right-click a placed bus with a template to rebind.
The GUI supports output-name search, individual recipe toggles, voltage-tier toggles and whole-page controls.
The lock to the left of the material-return button turns red for preview only; unlock it (green) to edit recipe settings.
Wiremill and Bender buses have seven independently supplied pages; all enabled pages remain available to ME.

Recipes follow the Power Tier shown on the machine scanner's Max Energy Input line, including upgrades from two energy hatches, and supported modes. Formed machines without energy hatches show Special mode with no recipe voltage limit.
Only suitable single-input, single-output recipes for the same material are included.
Changing settings first returns affected materials to ME; if any remain, the settings stay unchanged. A separate button returns materials manually.

**Mirror:** use a data stick to link a loaded bus in the same dimension. Right-click opens the host settings.
The mirror shares the host's materials with another controller.

#### ME Network Copy Tool

**Left-click a wirelessly bound GT ME hatch** to copy its network, then **right-click target hatches** to paste repeatedly.
Both the old and new cores must remain loaded, and you need access to both networks.
Craft the tool by itself to clear its saved configuration.
Craft an AE Memory Card with a Wireless ME Network Core; only the card is consumed, and the core is retained.

#### Wireless ME Network

1. Connect the core's front face to the main ME network and give the network a name.
2. Use the bookmark to favorite a network owned by you or accessible through your ServerUtilities team.
3. Sneak-place supported GT ME hatches to bind them, or use the wireless button in an existing hatch's GUI.

No data stick is needed. Owners and teammates can bind, unbind and favorite networks; renaming is owner-only.
Bound hatches and devices connected through them do not consume channels at the core; ordinary wired devices retain AE2's channel rules.
Cross-dimension links are configurable, and **both ends must remain loaded**. TenkeiTech does not load chunks for you.
Each core allows **1024 bindings** by default. Waila can show network information when installed.

#### Better ME Requester

Keep frequently used items and fluids on a restocking list and have them crafted automatically when stock runs low, saving repeated trips to the terminal to place orders.
Set a separate stock target, batch size and check interval for each material. One requester manages **256 entries** by default, adjustable up to **1024** in the config.

- **Batch restocking:** whenever stock falls below the target, request a full batch. With a target of 1000 and a batch size of 256, even a shortage of 10 triggers an order for 256, so stock may exceed the target.
- **Quick setup:** search by name, switch between grid and tall list views, and drag materials from NEI's item list or bookmarks. Enter amounts such as `1.5k` and intervals such as `1m30s`; fluid quantities use mB.
- **Individual controls:** left-click to edit, right-click to enable or disable, or click the triangle button to check stock immediately. Disabling, removing or changing a material cancels its current request.
- **CPU preference:** by default, use suitable CPUs set to accept only non-player requests first, then fall back to CPUs that allow all requests. This preference can be disabled in the config.
- **Status at a glance:** view current stock, targets and task status in the interface to check on restocking. Waila also shows CPU usage, tasks and network status.
- **Keep settings when moving:** breaking and placing the requester restores its restocking list without configuring each entry again. Breaking cancels its existing requests.

**Obtaining it:** use a **1:1 shapeless recipe** to convert to or from AE2FC's original ME Level Maintainer. Conversion clears the settings.
Selecting a material without a crafting pattern clears the material slot. Confirming then deletes that entry; canceling the edit keeps its previous settings.

### Items and Tools

#### Blocking Filter Cards

Let ME and dual interfaces ignore selected items and fluids in blocking mode.
Configure filters in the Cell Workbench; exact-NBT and ignore-NBT variants are available and work independently.

#### Automatic Extraction Card

Let ME and dual interfaces automatically recover pattern outputs from adjacent inventories and unlock once all outputs return through the same interface.
ME interfaces handle items; dual interfaces handle items and fluids. Supports configurable extraction faces, smart blocking and Resonating Patterns.

#### Resonating Pattern and Binding Card

Resonating Patterns let ME Interfaces send each ingredient to a different location or face.
Craft a regular, ultimate or AE2FC fluid **processing pattern** with an Ender Pearl, then sneak-scroll to select an input and right-click its destination.
Bind every nonempty input before placing the pattern in a vanilla or AE2FC Fluid ME Interface; both blocks and parts are supported.

Right-click the same face again, or sneak-use in air, to clear the selected binding. Hold Shift over the pattern to see each input and destination.
**Outputs must be returned by your existing automation.** Craft the pattern alone to restore its original type.
An Automatic Extraction Card can recover outputs from inventories beside this interface; it does not access remote bindings.
Editing and re-encoding it in a terminal also removes routing; removing it without saving preserves the bindings.

Craft a **Resonating Binding Card** from an AE Memory Card and Ender Pearl. Sneak-scroll selects a slot, sneak-use switches item/fluid mode,
and right-click binds a destination. Craft it with a processing or Resonating Pattern to copy targets in item/fluid input order.
The card is reusable; unset card slots preserve existing pattern bindings.

Crafting patterns and substitute inputs are unsupported.
In blocking mode, fluid inputs sharing one destination block must use the same fluid and side.

<details>
<summary>Resonating Pattern capacity limits</summary>

Input and output limits are 127 slots each. Each item input allows up to 1024 items in no more than 16 normal stacks;
each fluid input allows up to 2,147,483,647 mB.

</details>

#### Pattern Buffer Copy and Cut Tools

- **Copy:** sneak-right-click a buffer to copy its patterns and name; right-click a target to paste, using one blank pattern per copy.
  Catalysts and materials are not copied.
- **Cut:** sneak-right-click to take patterns, catalysts and related settings after returning input materials; right-click an empty buffer to move them there.
  Successful pasting empties the tool.

#### Better Multiblock Structure Hologram Projector

Based on the Multiblock Structure Hologram Projector, with build, channel-based replacement and projection-based dismantling modes. The item does not stack; the GUI's stack count simulates the original stacked quantity. The original blue icon is preserved while its white highlights cycle through rainbow colors.

- Right-click a controller to project; sneak-right-click to execute. Right-click air to open settings.
- Replacement affects only explicitly configured tier channels. Replacement and dismantling preserve controllers and hatches.
- Dismantling removes only valid structure blocks at their designated positions, accepting all valid channel tiers and preserving unrelated blocks.
- Defaults to **25 blocks per round and a 300 ms cooldown**, with a maximum round budget of **256**. The wrench settings also offer **Skip missing blocks**, disabled by default, to continue building past material shortages. Settings are independent of the original projector.
- Sneak-right-click air to configure native inventory providers and stack extractors. Compatible AE sources support extraction and returns; remainders go to your inventory or the ground.

Convert **1:1 in either direction** with the original Multiblock Structure Hologram Projector using single-item shapeless recipes. Outputs have fresh settings. Replacement and dismantling require a controller using GT's standard structure projection interface.

#### Useless Tools / Universal Wand

An all-purpose tool with infinite durability, fast mining, **114514 attack damage**, **+8 main-hand reach**,
Silk Touch X or Fortune X, and permanent Looting X. By default, players receive one on login if they have never received the gift; servers can disable this.
Built-in Soulbound keeps it with you after death and respawn, without an enchantment.
Hold it and press **G** to configure its functions.

| Category | Features |
| --- | --- |
| Mining | Normal/enhanced chain mining, mixed GT large/small ores, adjustable radius and count, protection mode, bedrock removal |
| Farming | Automatic harvesting in a 16x16x3 area, optional Crops NH crop sticks, shears and hoe |
| Collection | Collect harvest and kill drops into inventory or bound ME; collect corresponding kill experience |
| Building | Surface extension, angel placement, planar destruction, previews, undo and ME materials |
| Combat | Force kill, area attacks, extra skulls and spawn eggs for supported mobs |
| Utility | Flight, potion effects, player protection, advanced stealth, Ender IO teleportation and time acceleration |

##### Mining and Collection

- Hold the chain-mining key while mining. Adjust the enhanced radius and block limit in G settings; matching GT large and small ores can be mined together.
- With automatic harvesting enabled, hold the tool to harvest supported mature crops in a **16x16x3** area every second; protection mode pauses it.
  Supports Thaumic Bases crops. Enable crop-stick support to harvest Crops NH crops while retaining the crops and sticks.
- Sneak-right-click an AE Wireless Access Point to bind it; repeat on the same point to unbind.
  AE priority stores drops in ME first, then inventory or the ground.

##### Building Cores

| Core | Action |
| --- | --- |
| Construct | Right-click to extend a matching surface by up to **1024 blocks**; the offhand can select materials |
| Angel | Place one offhand block in the air, or search up to **16 blocks** behind a clicked surface |
| Destroy | Remove up to **81 connected blocks** on the clicked plane without harvest drops |

With building enabled, hold the undo key and right-click near the latest operation to undo it. History keeps **3 operations** by default and clears on logout.
The Construct core can use bound ME materials first, falling back to inventory/offhand; undo returns materials to the original ME network first.
Construct and Angel can place GT machine items from inventory or the offhand; Construct can also use bound ME stock.
Placed machines' inventories and settings are not copied. **GT machine placements cannot be undone, and Destroy cannot remove machines.**
Check the preview for other special-block restrictions.

##### Combat and Utility

- Area attacks extend up to **27x27**, three blocks above and below. Force kill and secondary area attacks exclude players and recognized allies.
- Beheading adds skull drops for supported skeletons, wither skeletons, zombies and creepers. Captured mobs' spawn eggs do not preserve equipment or names.
- Carry the wand for flight and configured potion effects; double-tap jump to fly, with **0.5x, 1x, 2x, 4x and 6x** speed settings.
  **Flight speed override** in G settings is on by default, prioritizing the wand's speed and slowing you faster after releasing controls. Turn it off to prioritize flight boosts from other equipment.
- Player protection blocks damage and clears harmful effects. Advanced stealth hides the player and equipment and stops that player from activating natural spawning or vanilla spawners.
  Special bosses and custom AI depend on compatibility.
- Enable **Warp suppression** to block Thaumcraft 4 warp events (including WarpTheory) while carrying the wand, with a custom chat message instead.
- Teleport uses Ender IO's **Staff of Teleportation** controls and range settings and is checked last. Building, undo, acceleration or another interaction that takes the click prevents teleportation.

##### Time Acceleration

Choose a rate and duration in G settings, then sneak-right-click a supported machine or random-ticking block.
Sneak-right-click prioritizes AE access point binding, then the selected GT wrench or wire cutter. A handled action prevents acceleration and teleportation.
Default rates reach **1024**, configurable by the server. Duration choices are **30 seconds**, **permanent with dynamic throttling**, and **permanent without idle throttling**.
Normal mode speeds up full operation with normal energy use; GT mode advances GT machine progress. Reapply after changing settings.
Targets show their rate and remaining time; permanent targets survive restarts and can be removed through placement history.
With time acceleration enabled, Ctrl-Shift-right-click cancels acceleration you applied to the target. Breaking the target automatically clears its acceleration.
Turning the master switch off ends your acceleration tasks. Rates do not guarantee proportional output and high settings increase server load.

##### Pattern Helpers

Hold the wand and press G, then open **NEE Recipe Writing Settings** under TenkeiTech to preserve programmed circuits,
record zero-amount catalysts, replace condensate with source fluids, or omit Cutter fluids. A one-time hint introduces these options;
the **TT** button in the terminal's processing pattern mode shows their status and opens a settings overlay. Closing it restores the original view.
Disable **Show TT button in pattern terminals** under **Universal Wand → Tools** in the mod config to hide the local shortcut; G still opens wand settings.
Keep the wand in your main inventory or hotbar. Only future transfers are affected; disable unwanted options if another recipe helper conflicts,
and configure each carried wand separately. Source fluids are for Condensate Assembly Debug; Cutter machines still need their fluids.

##### Default Controls

| Default control | Action |
| --- | --- |
| G | Open settings while holding the wand |
| Hold ~ | Chain mining |
| R | Remove targeted vanilla bedrock when enabled |
| Ctrl + right-click | Undo the latest building operation when building is enabled |
| Ctrl + Shift + right-click | Cancel target acceleration when time acceleration is enabled |
| V / Shift + V | Increase/decrease flight speed |
| Sneak-scroll | Change acceleration rate while holding the wand with acceleration enabled |

Registered key bindings can be changed in Minecraft's controls menu.
GT tools take priority over building and undo; turn tool mode off or choose a target the tool does not handle to use those actions.

Servers can restrict wand features. Disabled options appear grayed out and show a disabled tooltip.

### Performance Optimizations

[Terminal Pattern Uploads](#terminal-pattern-uploads) · [Automatic Machine Mode Switching](#automatic-machine-mode-switching) · [Quest Skipping](#quest-skipping-english)

#### Terminal Pattern Uploads

Encode a pattern in an AE Pattern Terminal, then click upload to install it directly in a target interface.

- List up to 512 interface name groups, search by name or recipe category, browse pages, and right-click to pin a target.
- **Ctrl + U** opens mappings to link recipe categories to interfaces.
- With automatic upload enabled, clicking upload sends the pattern to the unique matching target; choose manually when several match.
- **Shift-click the upload button** to undo the last upload. Undo is unavailable if the target changed or materials cannot be returned.
- Duplicate patterns can return a blank pattern to ME.

Uploads require a working ME network, permission and compatible empty slots. Searching or editing mappings does not upload patterns by itself.

#### Automatic Machine Mode Switching

Suitable machines switch processing modes to match their recipes:

- **Super Pattern Buffers and proxies:** transfer a GT recipe through NEE and encode it to process recipes in category groups. Hover over a pattern to see its category.
- **Template and circuit input buses:** select modes from their shape, mold or circuit category, without extra encoded patterns.

The machine must support the requested mode. Transfer and encode the recipe again to change categories or replace patterns without a category;
editing ingredients alone does not update it. This feature cannot restore processing progress already lost when a machine stopped.

<a id="quest-skipping-english"></a>

#### Quest Skipping

Choose **Other → Skip quest** in a quest's context menu and confirm to complete it while **forfeiting its rewards**. Skipped quests appear dark green.

Supports some unlocked, incomplete quests that consume no items, fluids or XP; repeatable and global quests are excluded. Requires BetterQuesting and server permission.

### Installation and Configuration

The current target is **Minecraft 1.7.10 / GTNH 2.9.0**, with GT5-Unofficial **5.09.54.265**,
AE2 **rv3-beta-1095-GTNH**, AE2 Fluid Crafting **1.5.116-gtnh**, and ServerUtilities **2.4.22**.

Place the regular player JAR in the instance's mods folder and remove older copies. Do not install -dev or -sources artifacts.
Multiplayer clients and servers need matching versions and dependencies. NEI shows registered recipes and valid template variants.

| Optional integration | Feature |
| --- | --- |
| NotEnoughEnergistics | Recipe transfer, pattern categories and wand pattern helpers |
| NotEnoughCharacters | Pinyin, initials and mixed-input search in template buses, pattern upload/mappings and requesters |
| Wildcard Pattern | Wildcard patterns in the Super Pattern Buffer |
| Backhand | Offhand building materials and extended-reach offhand placement |
| Crops NH | Automatic crop-stick harvesting |
| Ender IO | Wand teleportation |
| Waila | Machine stock and wireless network information |
| BetterQuesting ≥ 3.8.92 | Skip quests and forfeit their rewards |

Open **Mods → TenkeiTech → Config** for Pattern Upload, Wireless ME, Better ME Requester and Universal Wand settings. Server settings apply in multiplayer.
Changing the upload master switch requires a restart. Resolve machine-ID conflicts in config/TenkeiTech.cfg before creating a world; avoid changing IDs in an existing save.
Adjust the requester's entry limit, CPU preference and task limits in its config category. Saving applies in singleplayer; in multiplayer, edit the server configuration and restart.

**For server owners:** disabling time acceleration in the config clears all players' permanent acceleration targets in this save. Enabling it again does not restore them.

### Credits and License

Please report issues to this project with the mod version, affected feature and reproduction steps; include logs for crashes.
Thanks to GTNH, GregTech, AE2 and the related projects.
Special thanks to the following projects and their authors:

- [**GTLAdditions**](https://github.com/Dragonators/GTLAdditions): a functional reference for the ME Super Pattern Buffer.
- [**GTLCore**](https://github.com/GNSW/GTLCore): a functional reference for the Wireless ME Network Core and Wireless ME Network Bookmark.
- [**ExtendedAE_Plus**](https://github.com/GaLicn/ExtendedAE_Plus): terminal pattern uploads are ported from this project.
- [**AE2-Crystal-Science**](https://github.com/ExtremelyFrozen/AE2-Crystal-Science): Resonating Patterns are ported from this project.
- [**UselessMod**](https://github.com/SorrowMist/UselessMod): Useless Tools / Universal Wand is ported from this project.
- [**ConstructionWand**](https://github.com/Theta-Dev/ConstructionWand): the wand's building features draw on this project.
- [**AE2-PowerTools**](https://github.com/Aedial/AE2-PowerTools): the source of the Better ME Requester port and GUI backgrounds.

Unless otherwise marked, this project's original code and original assets use [GNU GPL v3.0 only](LICENSE). Existing LGPL and MIT file licenses and third-party copyright notices are retained; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
