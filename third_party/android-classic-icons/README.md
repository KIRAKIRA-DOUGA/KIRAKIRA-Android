# Android Classic Icons 视觉参考

历史搜索空结果插画参考用户提供的 `Android L Icons/Shadow/Clock.png`：大表盘、薄中性外框、三根指针、中心轴与斜向长阴影。用户同时提供的 `Settings.png` 用于对照设置搜索已有的分层风格；图中的蓝灰齿轮与薄荷绿中心曾作为配色参考。现用配色移植自 Cerasus，见[搜索空结果图形](../../docs/implementation/components.md#搜索空结果图形)。

- `Clock.png` SHA-256：`f1816b680c48b42f3f98fb4b9e3d03d880f02bbcdbfb53fc1b1770218b9da67c`
- `Settings.png` SHA-256：`5e60d39ca8f0cef1ad8b2e6046be0171cd4b51f0697d851fb41a88d2eb64cd3a`

用户后续提供的回溯时钟图用于确定外层宽箭带与大箭头的纸片层次；中间指针保留此前的直线和回拨设计，长度随后按表盘内径调整；指针与投影均限制在外框以内。参考图 SHA-256：`17a9958edc46cfe1a84eaa725caf96569de02cb8cc0b7c031e05a5b23e496ab8`。

[`HistorySearchIllustration.kt`](../../app/src/main/kotlin/moe/kirakira/ui/components/illustration/HistorySearchIllustration.kt) 使用 Compose 基础图形和计算路径重新绘制，没有打包参考 PNG，也未导入图片的像素或路径数据。新增独立投影的宽纸片式逆时针回转箭头与一次性回拨动画；箭头头部保持固定大小，随外圈逆时针扫切前沿绕钟盘转动，与指针共用设置齿轮已有的单条快起慢收曲线，与弧带使用同一角度生成连续轮廓。箭头正面全程保持不透明，柔和投影跟随其轮廓。参考图中的亮青箭头与深青表盘用于确定纸层的明暗关系，参考图用白色时分针和黄色秒针区分指针。现用配色见[搜索空结果图形](../../docs/implementation/components.md#搜索空结果图形)。图层共用 512 × 512 坐标和连续箭头轮廓；箭头头部向环带内外两侧等量延伸，适配 128dp 展示范围，提供可经 Android CLI 导出 PNG 的浅深背景静态 Compose 预览。

参考图随本次用户请求提供，未据目录名称将其标记为 AOSP 官方资产；此记录用于保留视觉参考来源，不声明该图片包的许可证。应用中未新增该图片包的运行时依赖或位图资源。
