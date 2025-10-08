<template>
  <textarea
    id="editor"
    :value="configuration"
    @input="$emit('update:configuration', $event.target.value)"
  ></textarea>
</template>

<script>
export default {
  name: "YamlConfigEditor",
  props: {
    configuration: String,
  },
  emits: ["update:configuration"],
};
</script>

<style scoped></style>
