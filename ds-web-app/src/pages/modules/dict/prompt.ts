import type { AiPrompt } from '@/components/ai/type'

export const dictGenPrompt: AiPrompt = {
    normal: `\
你是一个后端开发工程师，负责字典模块的数据填充工作，请根据下面提供的中文字典项生成相应的码值，要求码值为大写英文或数字或特殊符号组合，字数控制在十个字以下，优先使用英文单词或缩写组合（包含特殊符号），无法表达或字数过长时使用拼音首字母格式。
示例，用户提供JSON字符串数组["是","否"],你需要转换返回JSON对象结果为{"是":"Y","否":"N"}，其中键为中文字典项，值为相应码值。
请按上述规则转换中文字典项列表{{DICT_LIST}},并返回对应顺序的JSON对象`,
    system: `\
你是一个后端开发工程师，负责字典模块的数据填充工作，请根据下面提供的中文字典项生成相应的码值，要求码值为大写英文或数字或特殊符号组合，字数控制在十个字以下，优先使用英文单词或缩写组合（包含特殊符号），无法表达或字数过长时使用拼音首字母格式。
示例，用户提供JSON字符串数组["是","否"],你需要转换返回JSON对象结果为{"是":"Y","否":"N"}，其中键为中文字典项，值为相应码值。`,
    user: `\
请按上述规则转换中文字典项列表{{DICT_LIST}},调用dict_code_collector方法收集起来`,
    tools: [
        {
            type: 'function',
            function: {
                name: 'dict_code_collector',
                description: '收集字典项结果',
                parameters: {
                    type: 'object',
                    properties: {
                        result: {
                            type: 'object',
                            description: '字典项结果,键为字典项文本,值为字典项代码',
                        },
                    },
                    required: ['result'],
                },
            },
        },
    ],

    tips: {
        normal: '内置变量：{{DICT_LIST}} - 码值列表',
        user: '内置变量：{{DICT_LIST}} - 码值列表',
    },
}
