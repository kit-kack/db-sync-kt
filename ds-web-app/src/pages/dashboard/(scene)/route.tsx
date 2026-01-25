import { useParams } from 'react-router'

export function ScenePage() {
    const { sceneId } = useParams<{ sceneId: string }>()
    return <div>Scene Page {sceneId}</div>
}
