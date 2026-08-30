# OCR 与人工审核手册

## 当前处理方式

文本型 PDF 由 `PdfParser` 提取文字。没有文本层的图片型 PDF 会进入 OCR 路径：

1. PDF 页面渲染为图片。
2. PaddleOCR 后端返回 `page`、`bbox`、`text` 和 `confidence`。
3. `VisionExtractor` 将 token 转换为结构化字段候选值。
4. `ExtractionReconciler` 比较 OCR 与视觉抽取结果。
5. Java 确定性规则负责最终报价选择和单价判断。

当前仓库已经实现 `PaddleOcrAdapter` 协议边界和离线夹具适配器，但没有捆绑 PaddleOCR 模型文件。部署时需要根据服务器 CPU/GPU 环境注入实际识别后端。

## 必须人工审核的情况

- `PARSE_CONFLICT`：OCR 与视觉抽取的字段值不一致，特别是 `unit_price`。
- `LOW_CONFIDENCE`：候选字段置信度低于阈值。
- `NEED_RECONCILIATION_DATE`：对账单没有可确认的业务日期。
- `DUPLICATE_QUOTATION_VERSION`：最新有效日期有多个报价版本。
- `KEY_NOT_MATCHED`：标准化后仍无法匹配供应商、物料和规格。

## 审核时查看的信息

人工审核应优先查看报告中的以下列：

- `报价来源文件`
- `报价来源完整路径`
- `报价来源页码`
- `报价来源Sheet`
- `报价原始字段`
- `报价抽取置信度`
- `原因`

禁止仅根据 OCR 文本审批。需要打开来源文件，定位到对应页码或 Sheet，核对单价、币种、含税口径、单位和有效日期。

## 后续扩展

- 增加供应商模板配置和字段别名管理。
- 接入经过公司批准的 PaddleOCR 部署。
- 接入视觉模型时保留模型名称、版本、提示词版本和原始响应摘要。
- 将审核结果沉淀为模板规则，但不能用历史人工选择覆盖确定性财务规则。
- 在需要跨系统调用时，为现有 `AgentTool` 增加 MCP adapter；第一版内部工具接口保持不变。
