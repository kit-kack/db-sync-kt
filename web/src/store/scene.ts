import {createGlobalState, useLocalStorage} from "@vueuse/core";
import {ref} from "vue";

export interface SceneInstance {
  name: string;
  configuration: string;
  local?: SceneInstance;
  remote?: boolean;
}


export function useLocalSceneList(){
  return createGlobalState(()=> useLocalStorage<SceneInstance[]>('sceneList', []))()
}


export const $scene = ref<SceneInstance>({
  name: "",
  configuration: ""
})


export interface RunningSessionInfo{
  sessionId: string;
  execIpAddr: string;
}

export type RunningSessionKey = Partial<RunningSessionInfo> &{
  type?: 'self' | 'other'
}
