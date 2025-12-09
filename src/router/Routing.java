/**
 * Redes Integradas de Telecomunicacoes
 * MEEC/MIEEC/MERSIM 2025/2026
 *
 * Routing.java
 *
 * Encapsulates the routing functions, hosting multiple instances of 
 * Routing_process objects, and handles DATA packets
 *
 * @author  Luis Bernardo
 */

package router;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.*;


/**
 * Encapsulates the Routing functions, hosting multiple instances of 
 RoutingProcess objects, and handles DATA packets
 */
public class Routing implements Log {
    /** Maximum length of the Entry vector length */
    public final int MAX_ENTRY_VEC_LEN= 30;
    /** Time added to the period to define the TTL field of the ROUTE packets */ 
    public final int TTL_ADD= 6;
    
        
    /**
     * Create a new instance of a routing object, that encapsulates routing processes
     * @param local_name    local address
     * @param neig          Neighbour list
     * @param period        ROUTE timer period
     * @param areas         list of areas of the node
     * @param multi_addr    multicast IP address
     * @param multi_port    multicast port number
     * @param win           reference to main window object
     * @param ds            unicast datagram socket
     * @param tableObj      reference to routing table graphical object
     */
    public Routing(char local_name, NeighbourList neig, int period, 
            String areas, String multi_addr, int multi_port,
            Router win,  DatagramSocket ds, JTable tableObj) {
        this.local_name= local_name;
        this.areas= areas;
        if ((areas == null) || (areas.length()<1)) {
            Log2("Invalid areas in routing constructor");
            this.rprocesses= null;
        } else {
            // Creates the HashMap of RoutingProcesses
            this.rprocesses= new ConcurrentHashMap<>();            
            for (int i= 0; i<areas.length(); i++) {
                // Creates one routing process for each area and ...
                RoutingProcess rp= new RoutingProcess(this, win, neig, areas.charAt(i), period);
                this.rprocesses.put(areas.charAt(i), rp);  // ... adds it to the HashMap 
            }
        }
        
        this.neig= neig;
        this.local_TTL= period+TTL_ADD;
        this.win= win;
        this.ds= ds;
        this.tableObj= tableObj;
        // Initialize everything
        this.mdaemon= new MulticastDaemon(ds, multi_addr, multi_port, win, this);
        this.main_rtab= null;
        Log2("new Routing(local='"+local_name+"', period="+period+")");
    }

    
    /**
     * Start the Routing processes and timers
     * @return true is running, false if starting failed
     */
    public boolean start() {
        // Start mdaemon thread to receive multicast traffic
        if (!mdaemon.valid()) {
            return false;
        }
        if (!mdaemon.isAlive()) {
            mdaemon.start();
        }
        update_global_routing_table();
        start_announce_timer();
        return true;
    }


    /**
     * Return the local name
     * @return local address string
     */
    public char local_name() {
        return local_name;
    } 
 
    
    /** 
     * Return true if it belongs to area 'area' 
     * @param area  area number
     * @return true if inside area
     */
    public boolean in_area(char area) {
        return (areas != null) && (areas.indexOf(area) != -1);
    }

    
    /** 
     * Test if is running area '0' 
     * @return true if it belongs to 'area 0'
     */
    public boolean is_area0_running() {
        return (rprocesses != null) && (rprocesses.containsKey('0'));
    }

    
    /**
     * Return the RoutingProcess object associated to an area
     * @param area - the area selected
     * @return object reference, or null, if it does not exist
     */
    public RoutingProcess get_Routing_process(char area) {
        if (rprocesses == null) {
            return null;
        }
        return rprocesses.get(area);
    }

    
    /**
     * Handle the notification from the Routing process about route calculation
     * @param c_area area number
     */
    public void area_tab_calculated(char c_area) {
        
        if (areas.length() > 1) {
            // More than one area

            //Log("Routing.area_tab_calculated() does not support multiple areas yet!\n");
        
            // TASK 2b - complete the code 
            // Add code to support multiple areas
            // With multiple areas, the table from area 0 should be used as the global routing table
            // ...

            RoutingProcess rp= get_Routing_process(c_area);
            if (rp == null) {
                Log("Internal error: area_changed("+c_area+") - null area process\n");
                return;
            }

            //win.Log("Entrou!");

            if (c_area == '0') {
                // Update global routing table
                main_rtab = rp.get_routing_table();
            }

            else {
                main_rtab.merge_table(rp.get_routing_table(), ' ', ' ');
            }

            //Display routing table 
            update_routing_window();
    

        } else {
            // One area
            RoutingProcess rp= get_Routing_process(c_area);
            if (rp == null) {
                Log("Internal error: area_changed("+c_area+") - null area process\n");
                return;
            }
            // Update global routing table
            main_rtab = rp.get_routing_table();
            
            // main_rtab.Log_routing_table(this);
            
            // Display routing table 
            update_routing_window();
        }
    }

    
    /** 
     * Stop all the Routing processes and resets the Routing state
     */
    public void stop() {
        // Stop multicast daemon
        mdaemon.stopRunning();
        
        stop_announce_timer();
        // Clean Routing information
        if (rprocesses != null)
            rprocesses.clear();
        // Clean Routing table
        if (main_rtab != null)
            main_rtab.clear();
        // Clear Routing table window
        update_routing_window();

        mdaemon= null;
        local_name= ' ';
        neig= null;
        win= null;
        ds= null;
        tableObj= null;
    }
     
    
    /**
     * Prepare a ROUTE packet with the Neighbour information 
     * @param name  local name (address)
     * @param area  local area
     * @param seq   sequence number
     * @param vec   Neighbour Entry vector
     * @return the ROUTE packet, or null if error
     */
    public DatagramPacket make_ROUTE_packet(char name, char area, int seq, 
            Entry[] vec) {        
        if (vec == null) {
            Log("ERROR: null vec in send_ROUTE_packet\n");
            return null;
        }
        Log2("make_ROUTE_packet("+name+seq+","+local_TTL+","+"[");
        for (int i=0;i<vec.length;i++) {
            Log2(""+(i>0?",":"")+vec[i].toString());
        }
        Log2("])\n");
        
        ByteArrayOutputStream os= new ByteArrayOutputStream();
        DataOutputStream dos= new DataOutputStream(os);
        try {
            dos.writeByte(Router.PKT_ROUTE);
            dos.writeChar(name);
            dos.writeChar(area);
            dos.writeInt(seq);
            dos.writeInt(local_TTL);
            dos.writeInt(vec.length);
            for (Entry vec1 : vec) {
                vec1.writeEntry(dos);
            }
            byte [] buffer = os.toByteArray();
            DatagramPacket dp= new DatagramPacket(buffer, buffer.length);
            
            return dp;
        }
        catch (IOException e) {
            Log("Error making ROUTE: "+e+"\n");                    
            return null;
        }
    }
    
    
    /**
     * Return the local Entry vector for area 'area', used to prepare the ROUTE packet
     * @param area  area number
     * @return the Entry vector, or null if error
     */
    public Entry[] local_vec(char area) { //, boolean merge_area0)
        // Get local vector inside the area
        Entry[] lvec = neig.local_vec(false, area);
        if (lvec == null) { 
            // No local neighbours - null vector
            win.Log("no neighbours on area("+area+") in routing.local_vec\n");
            return null;
        }

        // TASK 2c - complete this function
        // This code is incomplete for the case where multiple areas coexist
        // When sending to non-zero areas, the core('0') routes must be sent
        // to the neighbour routers, excluding the routes that may produce loops!
        // ...

        // If we are sending to areas that are not '0',
        // We should send information about all other areas
        if (areas.length() > 1 && area != '0') {
        //if (areas.length() > 1) {
            //win.Log("Entrou\n");
            RoutingTable rt = new RoutingTable();
            rt.merge_table(main_rtab, area, ' ');
            Entry[] lvec2 = rt.get_Entry_vector(' ');
            if (lvec2 == null)
                return lvec;
            Entry[] lvec3 = new Entry[lvec.length + lvec2.length];
            for (int i = 0; i < lvec.length; i++)
                lvec3[i] = lvec[i];
            for (int i = lvec.length; i - lvec.length < lvec2.length; i++)
                lvec3[i] = lvec2[i - lvec.length];
            //win.Log("Entrou\n");
            //win.Log(lvec3.toString() + '\n');
            return lvec3;
        }
        
        // If we are sending a route packet to area '0',
        // We should send information about other areas that belong to this Routing
        else if (areas.length() > 1) {
            Entry[] lvec2;
            ArrayList<Entry> list = new ArrayList<Entry>();
            for (Entry e: lvec)
                list.add(e);
            //win.Log(list.toString() + '\n');
            RoutingTable rt;
            for (char area_c: areas.toCharArray()) {
                if (area_c == '0')
                    continue;
                rt = rprocesses.get(area_c).get_routing_table();
                if (!rt.is_valid())
                    continue;
                lvec2 = rt.get_Entry_vector('0');
                if (lvec == null)
                    continue;
                for (Entry e: lvec2)
                    list.add(e);
            }
            //win.Log(list.toString() + '\n');
            return (Entry[]) list.toArray(new Entry[0]);
        }
        
        
        return lvec;       
    }
    

    /**
     * Return the Routing table for area 'area' with only the direct neighbours (except for area '0')
     * @param area the area requested
     * @return the Routing table
     */
    public RoutingTable local_route_table(char area) {
        // Get local vec
        Entry[] lvec = neig.local_vec(true, area);
        if (lvec == null) { // No local information ??
            win.Log("Internal error in Routing.local_vec\n");
            return null;
        }
        RoutingTable auxtab= new RoutingTable();
       
        for (Entry lvec1 : lvec) {
            auxtab.add_route(new RouteEntry(lvec1, lvec1.dest, area));
        }

        //Log("Routing.local_route_table(area) not implemented yet for multiarea\n");
                
        // TASK 2a - complete this function
        // This function is incomplete for a multi-area routing LS protocol
        // OSPF has a core area ('0') that may connect other peripheric areas
        //     ('1'-'9') using a star topology. Therefore, the area '0' border
        //     routers disseminate the routes received from other areas on 
        //     area '0'and build a complete routing table.
        // ...

        if (area == '0' && areas.length() > 1) {
            for (int i = 0; i < areas.length(); i++) {
                char area_c = areas.charAt(i);
                if (area_c == '0')
                    continue;
                lvec = neig.local_vec(true, area_c);
                for (Entry lvec1: lvec)
                    auxtab.add_route(new RouteEntry(lvec1, lvec1.dest, area_c));                    
                //auxtab.merge_table(rprocesses.get(area_c).get_routing_table(), '0', local_name);
            }
        }

        return auxtab;
    }
 

    /** Unmarshalls unicast ROUTE packet e process it */
    /**
     * Unmarshall a ROUTE packet and process it
     * @param sender    the sender address
     * @param dp        datagram packet
     * @param ip        IP address of the sender
     * @param dis       input stream object
     * @return true if packet was handled successfully, false if error
     */
    public boolean process_ROUTE(char sender, DatagramPacket dp, 
            String ip, DataInputStream dis) {
        
        if (sender == local_name) {
            Log2("Packet loopback in process_ROUTE - ignored\n");
            return true;
        }
        try {
            char area= dis.readChar();
            if (!in_area(area)) {
                Log2("process_ROUTE ignored PKT_ROUTE("+sender+'('+area+"))");
                return true;   // Ignored packet
            }

            Log("PKT_ROUTE("+sender+'('+area+"),");
            String aux;
            int seq= dis.readInt();
            aux= "seq="+seq+",";
            int TTL= dis.readInt();
            aux+= "TTL="+TTL+",";
            int n= dis.readInt();
            aux+= "List:"+n+": ";
            if ((n<=0) || (n>MAX_ENTRY_VEC_LEN)) {
                Log("\nInvalid list length '"+n+"'\n");
                return false;
            }
            Entry [] data= new Entry [n];
            for (int i= 0; i<n; i++) {
                try {
                    data[i]= new Entry(dis);
                } catch(IOException e) {
                    Log("\nERROR - Invalid vector Entry: "+e.getMessage()+"\n");
                    return false;                    
                }
                aux+= (i==0 ? "" : " ; ") + data[i].toString();
            }
            Log(aux+")\n");

            // Update Router vector
            RoutingProcess rp = get_Routing_process(area);
            if (rp != null) {
                rp.process_ROUTE(sender, seq, TTL, data);
            }
            return rp != null;
            
        } catch (IOException e) {
            Log("\nERROR - Packet too short\n");
            return false;
        }
    }

    
    /**
     * Handle multicast ROUTE packets
     *
     * @param sender sender address
     * @param dp datagram packet received
     * @param ip IP address
     * @param dis input stream
     * @return true if handled successfully, false otherwise
     */
    public boolean process_multicast_ROUTE(char sender, DatagramPacket dp,
            String ip, DataInputStream dis) {
        if (sender == local_name) {
            // Packet loopback - ignore
            return true;
        }
        Log2("multicast ");
        return process_ROUTE(sender, dp, ip, dis);
    }
    

    /**
     * Recalculate Routing table
     */
    public synchronized void update_global_routing_table() {
        if (rprocesses == null) {
            Log("Internal error in update_routing_table: null route vector\n");
            return;
        }
        
        if (areas.length() > 1) {
          //win.Log("Routing.update_global_routing_table() does not support multiple areas\n");
          // This code will consider only the first area
          
          // TASK 2d - complete this function
          // Complete this function to calculate the global routing table for all areas
          // ...

            main_rtab = new RoutingTable();
            
            for (int i = 0; i < areas.length(); i++) {
                RoutingProcess rp= rprocesses.get(areas.charAt(i));
                if (rp != null) {
                    // Run dijkstra for the local area
                    rp.run_dijkstra();
                    win.Dijkstra_cnt++;     
                    main_rtab.merge_table(rp.get_routing_table(), ' ', ' ');
                }
            }
            
            return;
                    
        } 

        // Run Dijkstra for a single are
        RoutingProcess rp= rprocesses.get(areas.charAt(0));
        if (rp != null) {
            // Run dijkstra for the local area
            rp.run_dijkstra();
            win.Dijkstra_cnt++;     
            main_rtab= rp.get_routing_table();
        } else {
            Log("Internal error in update_global_routing_table: null rp0\n");
        }
        
        // Echo Routing table 
        update_routing_window();
    }
     
    
    /**
     * Display the Routing table in the GUI
     */
    public void update_routing_window() {
        Log2("update_routing_window\n");
        Iterator<RouteEntry> iter;
        if (main_rtab != null) {
            iter= main_rtab.iterator();

            // update window
            for (int i= 0; i<tableObj.getRowCount(); i++) {
                if ((main_rtab != null) && (iter != null) && iter.hasNext()) {
                    RouteEntry next= iter.next();
                    tableObj.setValueAt(""+next.dest,i,0);
                    tableObj.setValueAt(""+next.next_hop,i,1);
                    tableObj.setValueAt(""+next.next_hop_area,i,2);
                    tableObj.setValueAt(""+next.dist,i,3);
                } else {
                    tableObj.setValueAt("",i,0);
                    tableObj.setValueAt("",i,1);
                    tableObj.setValueAt("",i,2);
                    tableObj.setValueAt("",i,3);
                }
            }
        }

    }
        
    
    /**
     * Launches timers responsible for sending periodic ROUTE packets to 
     *  neighbours in all areas
     */
    private void start_announce_timer() {
        if (rprocesses == null) {
            return;
        }
        // Start timers for all areas
        // Start by timers for non core areas
        for (RoutingProcess rp : rprocesses.values()) {
            if (rp.area != '0')
                rp.start_announce_timer();
        }
        // Follow starting the core area timer
        RoutingProcess rp0= get_Routing_process('0');
        if (rp0 != null)
            rp0.start_announce_timer();
    }
    
    
    /** 
     * Stops the timer responsible for sending periodic ROUTE packets to 
     *  neighbours in all areas 
     */
    private void stop_announce_timer() {
        if (rprocesses == null) {
            return;
        }
        for (RoutingProcess rp : rprocesses.values()) {
            rp.stop_announce_timer();
        }
    }

    
    
    /***************************************************************************
     *              DATA HANDLING
     */
    
    /**
     * returns next hop to reach destination
     * @param dest destination address
     * @return the address of the next hop, or ' ' if not found.
     */
    public char next_Hop(char dest) {
        if (main_rtab == null) {
            return ' ';
        }
        return main_rtab.nextHop(dest);
    }

    
    /**
     * send a DATA packet using the Routing table and the neighbor information
     * @param dest destination address
     * @param dp   datagram packet object
     */
    public void send_data_packet(char dest, DatagramPacket dp) {
        if (win.is_local_name(dest)) {
            // Send to local node
            try {
                dp.setAddress(InetAddress.getLocalHost());
                dp.setPort(ds.getLocalPort());
                ds.send(dp);
                win.DATA_snt++;
            }
            catch (UnknownHostException e) {
                Log("Error sending packet to himself: "+e+"\n");
            }
            catch (IOException e) {
                Log("Error sending packet to himself: "+e+"\n");
            }
            
        } else { // Send to Neighbour Router
            char prox= next_Hop(dest);
            if (prox == ' ') {
                Log("No route to destination: packet discarded\n");
            } else {
                // Lookup Neighbour
                Neighbour pt= neig.locate_neig(prox);
                if (pt == null) {
                    Log("Invalid neighbour ("+prox+
                        ") in routing table: packet discarder\n");
                    return;
                }
                try {
                    pt.send_packet(ds, dp);
                    win.DATA_snt++;
                }
                catch(IOException e) {
                    Log("Error sending DATA packet: "+e+"\n");
                }
            }            
        }
    }

    
    /** Prepare a data packet; adds local_name to path
     * @param sender    sender address
     * @param seq       sequence number
     * @param dest      destination
     * @param msg       message string
     * @param path      path
     * @return  Datagram packet object 
     */
    public DatagramPacket make_data_packet(char sender, int seq, char dest, 
            String msg, String path) {
        ByteArrayOutputStream os= new ByteArrayOutputStream();
        DataOutputStream dos= new DataOutputStream(os);
        try {
            dos.writeByte(Router.PKT_DATA);
            dos.writeChar(sender);
            dos.writeInt(seq);
            dos.writeChar(dest);
            dos.writeShort(msg.length());
            dos.writeBytes(msg);
            dos.writeByte(path.length()+1);
            dos.writeBytes(path+win.local_name());
        }
        catch (IOException e) {
            Log("Error encoding data packet: "+e+"\n");
            return null;
        }
        byte [] buffer = os.toByteArray();
        return new DatagramPacket(buffer, buffer.length);
    }

    
    /** Prepare and send a data packet; adds local_name to path 
     * @param sender    sender address
     * @param seq       sequence number
     * @param dest      destination
     * @param msg       message string
     * @param path      path 
     */
    public void send_data_packet(char sender, int seq, char dest, String msg,
            String path) {
        if (!Character.isUpperCase(sender)) {
            Log("Invalid sender '"+sender+"'\n");
            return;
        }
        if (!Character.isUpperCase(dest)) {
            Log("Invalid destination '"+dest+"'\n");
            return;
        }
        DatagramPacket dp= make_data_packet(sender, seq, dest, msg, path);
        if (dp != null) {
            send_data_packet(dest, dp);
        }
    }

    
    /** unmarshal DATA packet e process it
     * @param sender    sender's address
     * @param dp        DatagramPacket object
     * @param ip        IP address
     * @param dis       DataInputStream object
     * @return  true if read was successful 
     */
    public boolean process_DATA(char sender, DatagramPacket dp, 
            String ip, DataInputStream dis) {
        try {
            Log("PKT_DATA");
            if (!Character.isUpperCase(sender)) {
                Log("Invalid sender '"+sender+"'\n");
                return false;
            }
            // Read seq
            int seq= dis.readInt();
            // Read Dest
            char dest= dis.readChar();
            // Read message
            int len_msg= dis.readShort();
            if (len_msg>255) {
                Log(": message too long ("+len_msg+">255)\n");
                return false;
            }
            byte [] sbuf1= new byte [len_msg];
            int n= dis.read(sbuf1,0,len_msg);
            if (n != len_msg) {
                Log(": Invalid message length\n");
                return false;
            }
            String msg= new String(sbuf1,0,n);
            // Read path
            int len_path= dis.readByte();
            if (len_path>Router.MAX_PATH_LEN) {
                Log(": path length too long ("+len_msg+">"+Router.MAX_PATH_LEN+
                    ")\n");
                return false;
            }
            byte [] sbuf2= new byte [len_path];
            n= dis.read(sbuf2,0,len_path);
            if (n != len_path) {
                Log(": Invalid path length\n");
                return false;
            }
            String path= new String(sbuf2,0,n);
            Log(" ("+sender+"-"+dest+"-"+seq+"):'"+msg+"':Path='"+path+win.local_name()+"'\n");
            // Test Routing table
            if (win.is_local_name(dest)) {
                // Arrived at destination
                Log("DATA packet reached destination\n");
                return true;
            } else {
                char prox= next_Hop(dest);
                if (prox == ' ') {
                    Log("No route to destination: packet discarded\n");
                    return false;
                } else {
                    // Send packet to next hop
                    send_data_packet(sender, seq, dest, msg, path);
                    return true;
                }
            }
        }
        catch (IOException e) {
            Log(" Error decoding data packet: " + e + "\n");
        }
        return false;       
    }
    
    
    /***************************************************************************
     *              Log functions
     */
    
    
    /**
     * Output the string to the log text window and command line
     * @param s log string
     */
    @Override
    public void Log(String s) {
        if (win != null) {
            win.Log(s);
        }
    }

    
    /**
     * Auxiliary log function - when more detail is required remove the comments
     * @param s log string
     */
    public final void Log2(String s) {
        //System.err.println(s);
        //if (win != null)
        //    win.Log(s);  // For detailed debug purposes
    }


    
    /***************************************************************************
     *              Variables
     */

    /** Routing table object */
    public RoutingTable main_rtab;
    /** HashMap of Routing process objects */
    private final ConcurrentHashMap<Character, RoutingProcess> rprocesses;
    
    /** Local address name */
    private char local_name;
    /** String with all local areas */
    private final String areas;
    /** Neighbour list */
    private NeighbourList neig;
    /** TTL value used in sent ROUTE packets */
    private final int local_TTL;
    /** Reference to main window with GUI */
    private Router win;
    /** Unicast datagram socket used to send packets */
    private DatagramSocket ds;
    /** Reference to graphical Routing table object */
    private JTable tableObj;

    // A multicast socket is used initialy to broadcast the ROUTE packets!
    public MulticastDaemon mdaemon;
}
