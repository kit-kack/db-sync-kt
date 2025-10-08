const { createGlobalState, useLocalStorage } = window.VueUse;
/**
 * @type { ()=> {value: {name: string,configuration: string}}[]>}
 */
window.useLocalSceneList = createGlobalState(() => useLocalStorage("sceneList", []));
