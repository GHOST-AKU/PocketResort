# 海湾 3D 概念存档

这里保留了海湾的正交模型和黄昏视角，供后续美术探索。Android 端独立使用二维海图，打包时不会引入此目录。

| Blender 4.3 场景 | 预览 |
| --- | --- |
| [度假村总图](Resort.blend) | [正交模型](bay_model.webp) |
| [黄昏海湾](Sunset.blend) | [双塔与海岸](sunset.webp) |

在单独的输出目录用 Blender 后台模式重建预览。最后一个参数为图宽，输出名称为 `bay_model.webp` 和 `sunset.webp`。

```sh
blender -b -P /path/to/model.py -- 1800
blender -b -P /path/to/sunset.py -- 1200
```
