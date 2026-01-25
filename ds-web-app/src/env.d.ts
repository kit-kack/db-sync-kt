declare type GetLoaderData<T> = T extends () => Promise<infer P> ? P : T
