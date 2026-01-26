import { loader } from '@monaco-editor/react'

import * as monaco from 'monaco-editor/esm/vs/editor/editor.api.js'
import 'monaco-editor/esm/vs/editor/contrib/find/browser/findController'
import 'monaco-editor/esm/vs/editor/contrib/folding/browser/folding'
import 'monaco-editor/esm/vs/editor/contrib/stickyScroll/browser/stickyScrollContribution'
import 'monaco-editor/esm/vs/editor/contrib/comment/browser/comment'
import 'monaco-editor/esm/vs/basic-languages/yaml/yaml.contribution'
// import 'monaco-editor/esm/vs/basic-languages/json/json.contribution'
import 'monaco-editor/esm/vs/basic-languages/sql/sql.contribution'
import 'monaco-editor/esm/vs/basic-languages/kotlin/kotlin.contribution'
import editorWorker from 'monaco-editor/esm/vs/editor/editor.worker?worker'
// import jsonWorker from 'monaco-editor/esm/vs/language/json/json.worker?worker'
// import yamlWorker from 'monaco-editor/esm/vs/language/yaml/yaml.worker?worker'
// import sqlWorker from 'monaco-editor/esm/vs/language/sql/sql.worker?worker'
// import kotlinWorker from 'monaco-editor/esm/vs/language/kotlin/kotlin.worker?worker'

self.MonacoEnvironment = {
    getWorker(_, label) {
        // if (label === 'json') {
        //     return new jsonWorker()
        // }

        // if (label === 'yaml') {
        //     return new yamlWorker()
        // }
        // if (label === 'sql') {
        //     return new sqlWorker()
        // }
        // if (label === 'kotlin') {
        //     return new kotlinWorker()
        // }
        return new editorWorker()
    },
}

loader.config({ monaco })
