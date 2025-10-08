const IMPORT_REGEX =
  /import\s+(?:(?:([\w*\s{},]+)\s+from)?\s+['"]([^'"]+)['"])/g;

// Created by kitkack
window.loadVueComponent = function (url) {
  const xhr = new XMLHttpRequest();
  xhr.open("GET", url, false);
  xhr.send();

  const code = xhr.responseText;
  // 获取 <template> 部分
  const template = code.match(/<template>([\s\S]*)<\/template>/)[1];
  // 获取 <script> 部分
  const script = code.match(/<script>([\s\S]*?)<\/script>/)[1];
  // // 获取 <style> 部分
  // const style = code.match(/<style>([\s\S]*?)<\/style>/)[1];

  const index = script.lastIndexOf("}");
  let newCode = script.substring(0, index - 1);
  const templateStr = "template: `" + template + "` }";
  if (newCode.trimEnd().endsWith(",")) {
    newCode += templateStr;
  } else {
    newCode += "," + templateStr;
  }

  const componentName = url.replace(/[/\\.]/g, "_");

  newCode = newCode
    .replace("export default", componentName + " = ")
    .replaceAll(IMPORT_REGEX, (match, p1, p2) => {
      // p2 路径进行特别处理
      return `const ${p1} = ${pathParse(url, p2)}`;
    });
  // console.trace(newCode);

  return eval(newCode);
};

/**
 * @param {string} context
 * @param {string} current
 */
function pathParse(context, current) {
  // 对于/libs/Vue.js特殊处理
  const index = current.indexOf("/libs/");
  if (index !== -1) {
    // 返回 Vue
    const lastIndex = current.indexOf(".", index);
    return current.slice(index + 6, lastIndex === -1 ? undefined : lastIndex);
  }
  // context: /view/Two.vue
  const paths = context.split("/");
  if (context.endsWith(".vue")) {
    paths.pop();
  }
  // current: ../test/One.vue
  for (const p of current.split("/")) {
    if (p === ".") {
      continue;
    } else if (p === "..") {
      paths.pop();
    } else {
      paths.push(p);
    }
  }
  // 最终拼接
  return `loadVueComponent('${paths.join("/")}')`;
}
