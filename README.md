# Java 并发示例集：线程、线程池、虚拟线程与 JMM

本仓库收集了一组**经过真实编译与运行验证**的 Java 21 并发示例，覆盖 Java 线程基础、线程池原理、虚拟线程（JEP 444）以及 Java 内存模型（JMM）与内存屏障。每个示例都是**单文件、可直接运行**的，并附带在 JDK 21.0.2 上采集的真实运行输出。

> 这些示例是技术博客《Java 线程、线程池与虚拟线程：从原理到生产实践》的配套代码。所有输出均为实际运行结果的原样摘录，未做伪造或修饰。

## 环境要求

| 项目 | 版本 / 要求 |
|---|---|
| JDK | **21 LTS**（已在 `21.0.2` 上验证；虚拟线程需 JDK 21+） |
| 构建工具 | **不需要**——使用 JDK 的单文件源码启动模式，无需 Maven / Gradle |
| 操作系统 | 跨平台；Windows 下需注意编码设置（见下文） |

确认环境：

```bash
java -version
# java version "21.0.2" 2024-01-16 LTS
```

## 目录结构

```text
.
├── README.md              # 本说明文件
└── code/
    ├── src/               # 11 个 Java 示例源码（自包含，单文件可运行）
    └── output/            # 对应的 11 份真实运行输出（.txt）
```

## 示例清单

| # | 源码 | 覆盖知识点 |
|---|---|---|
| 1 | `code/src/ThreadBasicsDemo.java` | 三种创建线程方式、6 种线程状态、interrupt 协作、守护线程、join |
| 2 | `code/src/SyncDemo.java` | 竞态条件复现、synchronized、ReentrantLock、AtomicInteger(CAS)、volatile 可见性 |
| 3 | `code/src/JmmDemo.java` | JMM 可见性、happens-before 传递性、volatile 非原子性、VarHandle 显式屏障、DCL 单例 |
| 4 | `code/src/ThreadLocalDemo.java` | ThreadLocal 线程隔离、InheritableThreadLocal 父子传递、remove 防泄漏 |
| 5 | `code/src/ThreadPoolDemo.java` | ThreadPoolExecutor 执行流程、四种拒绝策略、监控指标、优雅关闭 |
| 6 | `code/src/ForkJoinDemo.java` | 分治任务 RecursiveTask、工作窃取、并行流对比 |
| 7 | `code/src/CompletableFutureDemo.java` | 异步编排、thenCombine/allOf/anyOf、异常处理、回调线程差异 |
| 8 | `code/src/VirtualThreadBasics.java` | 四种创建方式、虚拟线程属性、载体线程、ThreadLocal 支持 |
| 9 | `code/src/VirtualThreadPerfDemo.java` | 1 万阻塞任务下平台线程池 vs 虚拟线程吞吐量对比 |
| 10 | `code/src/PinningDemo.java` | synchronized 导致虚拟线程 pinning 的复现与 ReentrantLock 对照 |
| 11 | `code/src/StructuredConcurrencyDemo.java` | 结构化并发（JEP 453 预览）、ShutdownOnFailure / ShutdownOnSuccess |

## 快速开始

在项目根目录执行（**无需编译**，Java 单文件源码模式会自动编译运行）：

```bash
# 通用形式（Windows / Linux / macOS 相同，路径用正斜杠）
java -Dfile.encoding=UTF-8 code/src/ThreadBasicsDemo.java
java -Dfile.encoding=UTF-8 code/src/SyncDemo.java
java -Dfile.encoding=UTF-8 code/src/JmmDemo.java
java -Dfile.encoding=UTF-8 code/src/ThreadPoolDemo.java
java -Dfile.encoding=UTF-8 code/src/VirtualThreadPerfDemo.java
```

`-Dfile.encoding=UTF-8` 保证中文输出编码正确（见"注意事项"）。

### 需要特殊参数的示例

```bash
# PinningDemo：开启 pinned 线程栈追踪，观察 synchronized 内阻塞导致的载体固定
java -Dfile.encoding=UTF-8 -Djdk.tracePinnedThreads=short code/src/PinningDemo.java

# StructuredConcurrencyDemo：JEP 453 是 JDK 21 的预览 API，必须启用预览
java -Dfile.encoding=UTF-8 --enable-preview --source 21 code/src/StructuredConcurrencyDemo.java
```

## 关于运行输出

`code/output/` 下每个 `.txt` 文件都是对应示例在 JDK 21.0.2 上的真实输出，例如：

```text
# VirtualThreadPerfDemo.txt 摘录：1 万个阻塞 100ms 的任务
[平台线程池(100线程)] 完成=10000, 总耗时=10079 ms
[虚拟线程(每任务一线程)] 完成=10000, 总耗时=323 ms
```

```text
# PinningDemo.txt 摘录：-Djdk.tracePinnedThreads=short 打印的固定栈
Thread[#29,ForkJoinPool-1-worker-1,5,CarrierThreads]
    PinningDemo.lambda$synchronizedBlocking$0(PinningDemo.java:18) <== monitors:1
```

**重要说明**：

- 并发执行具有不确定性，涉及竞态的数值每次运行都可能不同。例如 `SyncDemo` 的 `unsafeCounter` 与 `JmmDemo` 的 `volatile++`，多次运行的实际值不一样是**正常现象**，恰好证明了竞态的存在。
- 时间戳、线程调度顺序、性能耗时同样每次不同。输出文件记录的是某一次真实运行的结果。
- 虚拟线程吞吐量对比旨在说明"阻塞即卸载带来的吞吐提升"，不是严格的性能基准测试（benchmark）。

## 注意事项

1. **Windows 控制台中文乱码**：JDK 21 在 Windows（代码页 936/GBK）下，`System.out.printf("%s")` 与 `String.format` 的格式化路径可能因 locale 转码产生中文乱码，而 `println` 正常。因此本仓库所有示例的日志统一使用 `StringBuilder` 拼接 + `println` 拼接输出，保证跨平台干净输出。运行时请加 `-Dfile.encoding=UTF-8`。
2. **结构化并发是预览 API**：`StructuredTaskScope` 在 JDK 21 中为预览特性，必须带 `--enable-preview --source 21` 运行；未来版本 API 可能变化，请按所用 JDK 版本核验。
3. **Pinning 的版本演进**：JDK 21 中 `synchronized` 内阻塞会导致虚拟线程被钉住（pinning）；后续版本可能已改进（参见 JEP 491）。请用上面的命令在本机重新验证。
4. **反汇编限制**：本机缺少 hsdis 插件，`-XX:+PrintAssembly` 报 `Loading hsdis library failed`，因此 JMM 示例走的是**行为契约验证**，未给出汇编级屏障证据。

## 技术依据

内容以官方规范与源码为准，而非记忆或第三方二手解读：

- [JEP 444: Virtual Threads](https://openjdk.org/jeps/444) — 虚拟线程，JDK 21 正式版
- [JEP 453: Structured Concurrency (Preview)](https://openjdk.org/jeps/453) — 结构化并发，JDK 21 预览
- [JEP 491: Synchronize Virtual Threads without Pinning](https://openjdk.org/jeps/491) — pinning 的后续改进
- [JLS SE 21 §17.4.5 Happens-before Order](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4.5) — happens-before 规则与 data race 定义
- [JSR-133 Java Memory Model Cookbook](https://gee.cs.oswego.edu/dl/jmm/cookbook.html) — 内存屏障与 volatile 插入规则
- `JAVA_HOME/lib/src.zip` 中的 `ThreadPoolExecutor`、`Thread`、`VirtualThread` 源码

## 许可

示例代码仅供学习与交流使用，可自由复制、修改和运行。

---

# 关于作者

> 源码猿（master336）—— 一个把「踩过的坑」写成「别人脚下的路」的技术作者。

## 一句话介绍

**源码猿（master336）**，现就职于**某公司**，担任**高级技术架构师 / 产品售前专家**（腾讯云开发者社区认证）。长期深耕 Java 后端与分布式架构，近年将主要精力投向 **AI Agent、大模型私有化部署与工程化落地**，坚持用「能跑通、可复现、讲原理」的标准写每一篇文章。

## 身份与平台

| 平台 | 主页 | 身份 / 荣誉 |
| --- | --- | --- |
| CSDN 博客 | [master336.blog.csdn.net](https://master336.blog.csdn.net) | 人工智能领域**新星创作者**，原力等级 **298**，累计获赞 **461** 次、评论 **86** 条 |
| 腾讯云开发者社区 | [cloud.tencent.com/developer/user/1558800](https://cloud.tencent.com/developer/user/1558800) | 认证作者 · 某公司｜高级技术架构师、产品售前专家 |

## 技术视野

作者的写作版图横跨「从底层到应用、从传统工程到 AI 原生」的完整链路：

- **后端与架构**：Java、Spring / SpringBoot / SpringCloud、微服务架构、Maven
- **数据与存储**：MySQL、Redis、PostgreSQL、Greenplum、GaussDB、ETL 与大数据处理
- **运维与基础设施**：Linux、Nginx、操作系统、网络协议（TCP/UDP、HTTP/HTTPS、OSI 七层模型）、RabbitMQ
- **前端与客户端**：JavaScript、CSS、Vue.js、HTML、Android、微信小程序
- **AI 与智能化**：机器学习、NLP、图像处理、数据分析、AIGC
- **AI 工程化（近期主线）**：AI Agent 架构与多智能体协同、Ollama / ComfyUI 私有大模型部署、MCP 协议、Skill 资产化、大模型评测与上下文召回

## 写作风格

不同于「Hello World 式」的速食教程，作者的文章有三个鲜明特点：

1. **讲透原理** —— 不满足于告诉你「怎么做」，更在意解释「为什么这么做」；
2. **给出可落地的工程** —— 完整目录结构、核心代码、硬件选型、避坑清单，拿来就能改；
3. **有数据、有出处** —— 明确区分哪些是实测、哪些是预测、哪些不可横向比较，拒绝拍脑袋结论。

近期在腾讯云开发者社区连续产出《用 CodeArts 把一个自托管云相册真正做完》《Ollama 私有大模型部署与生态配置完全指南》《从零构建 AI Agent：一份写给工程师的深度开发指南》《一次讲透 HTTP 与 HTTPS》等长文，几乎保持日更节奏。

## 联系方式

- CSDN：[https://master336.blog.csdn.net](https://master336.blog.csdn.net)
- 腾讯云开发者社区：[https://cloud.tencent.com/developer/user/1558800](https://cloud.tencent.com/developer/user/1558800)

---

## ☕ 支持作者

看到这里，说明你已经陪我读到了文章的最后。

如果这些文字曾经帮你**少踩一个坑、少熬一个夜、少走一次弯路**，那它就是有价值的。写作这件事，靠的不只是兴趣，还有一台够用的机器、几个付费的实验环境、以及愿意花在查证与实测上的时间。

**你的每一份支持，都会变成下一篇文章里的一个真实实验、一次更深入的拆解。**

> 不用有压力 —— 一杯咖啡的钱，就足够让我开心很久。
> 当然，一个点赞、一条评论、一次转发，同样是最好的鼓励。

### 打赏渠道

<div align="center">

| 微信支付 | 支付宝 |
| :---: | :---: |
| ![微信支付二维码](images/wx.png) | ![支付宝二维码](images/zfb.jpg) |
| *推荐使用微信支付* | *支持信用卡 / 花呗付款* |

</div>

### 不打烊的支持方式

如果不方便打赏，下面这些同样珍贵：

- 👍 **点赞** —— 让更多人看到这篇内容
- ⭐ **收藏** —— 下次要用时能第一时间找到
- 💬 **评论** —— 你的问题常常是下一篇选题的起点
- 🔗 **转发** —— 把有用的东西分享给需要的朋友

感谢每一位读到这里的人。我们下篇文章见。

---

*Made with ❤️ by 源码猿（master336）*
