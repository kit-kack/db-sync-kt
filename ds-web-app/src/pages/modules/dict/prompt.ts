export const DICT_GEN_PROMPT_PLACEHOLDER = '<DICT_LIST>'

export const DICT_GEN_PROMPT_DESC =
    '提示词中可使用内置变量 <DICT_LIST>，调用时会替换为待生成的中文字典项 JSON 数组（如 ["是","否"]）。AI 需返回 JSON 对象，键为字典文本，值为对应码值，例如 {"是":"Y","否":"N"}。'

/**
 * 字典生成模块 AI_PROMPT 配置的默认提示词
 */
export const DEFAULT_DICT_GEN_PROMPT = `你是一个后端开发工程师，负责字典模块的数据填充工作，请根据下面提供的中文字典项生成相应的码值，要求码值为大写英文或数字或特殊符号组合，字数控制在十个字以下，优先使用英文单词或缩写组合（包含特殊符号），无法表达或字数过长时使用拼音首字母格式。
示例，用户提供JSON字符串数组["是","否"],你需要转换返回JSON对象结果为{"是":"Y","否":"N"}，其中键为中文字典项，值为相应码值。
请按上述规则转换中文字典项列表<DICT_LIST>,并返回对应顺序的JSON对象`
