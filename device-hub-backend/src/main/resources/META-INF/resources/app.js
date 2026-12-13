const rows = {};
let disconnected = false;

async function loadDevices() {
    const response = await fetch("/devices");
    const list = await response.json();
    for (const device of list) {
        updateRow(device);
    }
}

function startStream() {
    const stream = new EventSource("/devices/stream");

    stream.onopen = function () {
        document.getElementById("connection").textContent = "Live";
        document.getElementById("connection").className = "live";
        document.getElementById("device-table").classList.remove("stale");
        if (disconnected) {
            disconnected = false;
            loadDevices();
        }
    };

    stream.onmessage = function (event) {
        updateRow(JSON.parse(event.data));
    };

    stream.onerror = function () {
        disconnected = true;
        document.getElementById("connection").textContent = "Connection lost, data may be outdated. Reconnecting…";
        document.getElementById("connection").className = "lost";
        document.getElementById("device-table").classList.add("stale");
    };
}

function updateRow(device) {
    let row = rows[device.id];
    if (row === undefined) {
        row = createRow(device);
        rows[device.id] = row;
    }

    row.status.textContent = device.online ? "online" : "offline";
    row.status.className = device.online ? "online" : "offline";
    row.value.textContent = device.lastValue === null ? "–" : device.lastValue.toFixed(1) + " °C";
    row.seen.textContent = device.lastSeen === null ? "–" : new Date(device.lastSeen).toLocaleTimeString();
    row.interval.textContent = device.intervalSeconds === null ? "–" : device.intervalSeconds + " s";
    row.command.textContent = describeCommand(device.lastCommand);
    row.command.className = device.lastCommand === null ? "" : "command-" + device.lastCommand.status.toLowerCase();
    row.button.disabled = !device.online;
}

function createRow(device) {
    const tr = document.createElement("tr");

    const idCell = document.createElement("td");
    idCell.textContent = device.id;

    const input = document.createElement("input");
    input.type = "number";
    input.min = "1";
    input.max = "3600";
    input.value = device.intervalSeconds === null ? "5" : String(device.intervalSeconds);

    const button = document.createElement("button");
    button.textContent = "Set";
    button.addEventListener("click", function () {
        sendInterval(device.id, input.value);
    });

    const controls = document.createElement("td");
    controls.appendChild(input);
    controls.appendChild(button);

    const row = {
        status: document.createElement("td"),
        value: document.createElement("td"),
        seen: document.createElement("td"),
        interval: document.createElement("td"),
        command: document.createElement("td"),
        button: button
    };

    tr.appendChild(idCell);
    tr.appendChild(row.status);
    tr.appendChild(row.value);
    tr.appendChild(row.seen);
    tr.appendChild(row.interval);
    tr.appendChild(row.command);
    tr.appendChild(controls);
    document.getElementById("devices").appendChild(tr);

    return row;
}

function describeCommand(command) {
    if (command === null) {
        return "–";
    }
    return "→ " + command.requestedInterval + " s: " + command.status.toLowerCase();
}

async function sendInterval(deviceId, value) {
    const message = document.getElementById("message");
    message.textContent = "";

    let response;
    try {
        response = await fetch("/devices/" + encodeURIComponent(deviceId) + "/interval", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ intervalSeconds: Number(value) })
        });
    } catch (error) {
        message.textContent = "Backend not reachable, command for " + deviceId + " was not sent.";
        return;
    }

    if (!response.ok) {
        message.textContent = "Command for " + deviceId + " failed: " + await response.text();
    }
}

async function main() {
    await loadDevices();
    startStream();
}

main();