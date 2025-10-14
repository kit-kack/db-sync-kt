import axios from "axios";

const $axios = axios.create({
  baseURL: "http://localhost:8080"
})

// 设置和保存 dbsessionid
$axios.interceptors.request.use(function (config) {
  // 从sesssion取到session
  const session = sessionStorage.getItem("dbsessionid");
  if (session) {
    // 放入请求头中
    config.headers["dbsessionid"] = session;
  }
  return config;
});

$axios.interceptors.response.use(function (res) {
  // 获取session
  const sessionId = res.headers["dbsessionid"];
  if (sessionId) {
    // 放入session
    sessionStorage.setItem("dbsessionid", sessionId);
  }
  return res;
});


export {
  $axios,
}
