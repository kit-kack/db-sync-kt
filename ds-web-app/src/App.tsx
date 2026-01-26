import { Button, Center, Stack } from '@mantine/core'
import { useState } from 'react'
import { DialogBoldDuotone } from '@solar-icons/react-perf'

function App() {
    const [count, setCount] = useState(0)

    return (
        <>
            <Center h="100vh">
                <Stack>
                    <Button leftSection={<DialogBoldDuotone size={16} />}> Hello Mantine</Button>
                    <Button variant="subtle"> Hello Mantine</Button>
                    <Button
                        variant="subtle"
                        leftSection={<DialogBoldDuotone size={16} />}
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