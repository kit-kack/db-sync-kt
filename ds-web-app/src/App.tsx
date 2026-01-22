import { Button, Center, Stack } from '@mantine/core'
import { useState } from 'react'

function App() {
    const [count, setCount] = useState(0)

    return (
        <>
            <Center h="100vh">
                <Stack>
                    <Button> Hello Mantine</Button>
                    <Button variant="subtle"> Hello Mantine</Button>
                    <Button
                        className="bg-blue-500! text-white"
                        onClick={() => setCount((count) => count + 1)}
                    >
                        Hello {count}
                    </Button>
                </Stack>
            </Center>
        </>
    )
}

export default App
