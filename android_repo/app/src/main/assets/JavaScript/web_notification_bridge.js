(function() {
    if (window.__fluxgetNotifInstalled) return;
    window.__fluxgetNotifInstalled = true;
    var _seq = 0;
    var _pending = {};
    function FluxGetNotification(title, options) {
        if (!(this instanceof FluxGetNotification)) return;
        options = options || {};
        FluxGetNotificationBridge.postNotification(
            String(title || ''),
            String(options.body || ''),
            String(options.tag || '')
        );
    }
    FluxGetNotification.prototype.close = function() {};
    Object.defineProperty(FluxGetNotification, 'permission', {
        get: function() {
            return FluxGetNotificationBridge.getPermissionState(String(window.location.hostname || ''));
        },
        configurable: true
    });
    FluxGetNotification.requestPermission = function(callback) {
        var id = String(++_seq);
        return new Promise(function(resolve) {
            _pending[id] = function(result) {
                delete _pending[id];
                if (typeof callback === 'function') callback(result);
                resolve(result);
            };
            FluxGetNotificationBridge.requestPermission(id);
        });
    };
    window._FluxGetResolvePermission = function(id, result) {
        var cb = _pending[String(id)];
        if (cb) cb(result);
    };
    window.Notification = FluxGetNotification;
})();
