const devices = {};

async function loadDevices() {
    const response = await fetch("/devices");
    const list = await response.json();
    for (const device of list) {
        devices[device.id] = device;
    }
    render();
}

function startStream() {
    const stream = new EventSource("/devices/stream");

    stream.onopen = function () {
        document.getElementById("connection").textContent = "Live";
    };

    stream.onmessage = function (event) {
        const device = JSON.parse(event.data);
        devices[device.id] = device;
        render();
    };

    stream.onerror = function () {
        document.getElementById("connection").textContent = "Connection lost, reconnecting…";
    };
}

function render() {
    const tbody = document.getElementById("devices");
    tbody.textContent = "";

    const ids = Object.keys(devices).sort();
    for (const id of ids) {
        const device = devices[id];
        const row = document.createElement("tr");

        row.appendChild(cell(device.id));

        const status = cell(device.online ? "online" : "offline");
        status.className = device.online ? "online" : "offline";
        row.appendChild(status);

        const value = device.lastValue === null ? "–" : device.lastValue.toFixed(1) + " °C";
        row.appendChild(cell(value));

        const seen = device.lastSeen === null ? "–" : new Date(device.lastSeen).toLocaleTimeString();
        row.appendChild(cell(seen));
        const interval = device.intervalSeconds === null ? "–" : device.intervalSeconds + " s";
        row.appendChild(cell(interval));

        tbody.appendChild(row);
    }
}

function cell(text) {
    const td = document.createElement("td");
    td.textContent = text;
    return td;
}

async function main() {
    await loadDevices();
    startStream();
}

main();