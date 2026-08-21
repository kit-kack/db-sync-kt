A: select * from [[comm_text_resource]] where xxx in ('xxxx','wdfdf') and effective = true
B: select * from [[comm_text_resource]] where xxx in ('xxxx','wdfdf') and effective = true
A compare B with [item_code] ignore [id,version]
generate:
    update [[comm_text_resource]] set effective = false where item_code = 'xxx'
    delete * from [[comm_text_resource]] where id = 'xxx'
    insert .....