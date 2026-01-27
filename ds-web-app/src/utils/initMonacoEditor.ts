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

loader.config({ monaco })
