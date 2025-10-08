const db_utils = {
  formatFileSize: function (size) {
    if (size < 1024) {
      return size + "B";
    } else if (size < 1024 * 1024) {
      return (size / 1024).toFixed(2) + "KB";
    } else if (size < 1024 * 1024 * 1024) {
      return (size / 1024 / 1024).toFixed(2) + "MB";
    }
  },

  formatTime: function (timestamp) {
    const difftime = (Date.now() - timestamp) / 1000;
    const days = Math.trunc(difftime / 86400); // 天  24*60*60*1000
    if (days > 0) {
      const date = new Date(timestamp);
      const baseTimeStr = date.toLocaleTimeString();
      if (days > 10) {
        return new Date(timestamp).toLocaleDateString() + " " + baseTimeStr;
      } else if (days === 1) {
        return "昨天" + baseTimeStr;
      } else if (days === 2) {
        return "前天" + baseTimeStr;
      } else {
        return days + "天前" + baseTimeStr;
      }
    }
    const hours = Math.trunc(difftime / 3600) - 24 * days; // 小时 60*60 总小时数-过去的小时数=现在的小时数
    if (hours > 0) {
      return hours + "小时前";
    }
    const minutes = Math.trunc((difftime % 3600) / 60); // 分钟 -(day*24) 以60秒为一整份 取余 剩下秒数 秒数/60 就是分钟数
    if (minutes > 0) {
      return minutes + "分钟前";
    }
    const seconds = Math.trunc(difftime % 60); // 以60秒为一整份 取余 剩下秒数

    if (seconds > 0) {
      return seconds + "秒前";
    }
    return "现在";
  },
};

window.db_utils = db_utils;
// Vue.prototype.utils = $utils;
// Vue.__proto__.utils = $utils;
